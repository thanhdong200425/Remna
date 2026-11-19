package com.dong.remna.feature.profile.ui

import app.cash.turbine.test
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.auth.AuthNotice
import com.dong.remna.core.testing.AuthFixtures
import com.dong.remna.core.testing.FakeAuthRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class UserSettingsViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val auth = FakeAuthRepository().apply { setUser(AuthFixtures.user) }

    /** The state of [AuthFixtures.user]: an email account with a password and no name. */
    private val signedIn = UserSettingsUiState(email = "an@example.com", hasPassword = true)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the screen shows the email, the sign-in method and the saved name`() = runTest {
        auth.setUser(AuthFixtures.user.copy(hasPassword = false, hasGoogle = true, displayName = "An"))

        val viewModel = UserSettingsViewModel(auth)

        assertEquals(
            UserSettingsUiState(email = "an@example.com", hasGoogle = true, name = "An", savedName = "An"),
            viewModel.uiState.value,
        )
    }

    // --- the name -------------------------------------------------------------------------------

    @Test
    fun `Save is off until the name differs from the saved one`() = runTest {
        auth.setUser(AuthFixtures.user.copy(displayName = "An"))
        val viewModel = UserSettingsViewModel(auth)
        assertFalse(viewModel.uiState.value.canSaveName)

        // Spaces at the ends are cut before the save, so they are no change.
        viewModel.onNameChange(" An ")
        assertFalse(viewModel.uiState.value.canSaveName)

        viewModel.onNameChange("Binh")
        assertTrue(viewModel.uiState.value.canSaveName)
    }

    @Test
    fun `a name is saved without the spaces at its ends, and the host is told`() = runTest {
        val viewModel = UserSettingsViewModel(auth)
        viewModel.onNameChange("  An  ")

        viewModel.events.test {
            viewModel.saveName()
            advanceUntilIdle()

            assertEquals(UserSettingsEvent.NameSaved, awaitItem())
        }
        assertEquals(listOf<String?>("An"), auth.savedDisplayNames)
        assertEquals(signedIn.copy(name = "An", savedName = "An"), viewModel.uiState.value)
        assertEquals("An", auth.user.value?.displayName)
    }

    @Test
    fun `an empty field removes the name`() = runTest {
        auth.setUser(AuthFixtures.user.copy(displayName = "An"))
        val viewModel = UserSettingsViewModel(auth)
        viewModel.onNameChange("   ")

        viewModel.saveName()
        advanceUntilIdle()

        assertEquals(listOf<String?>(null), auth.savedDisplayNames)
        assertEquals(signedIn, viewModel.uiState.value)
    }

    @Test
    fun `a name that is too long shows a field error and sends nothing`() = runTest {
        val viewModel = UserSettingsViewModel(auth)
        viewModel.onNameChange("a".repeat(51))

        viewModel.saveName()
        advanceUntilIdle()

        assertEquals(NameError.TooLong, viewModel.uiState.value.nameError)
        assertTrue(auth.savedDisplayNames.isEmpty())

        // 50 is the limit, so it goes to the server.
        viewModel.onNameChange("a".repeat(50))
        assertNull(viewModel.uiState.value.nameError)
        viewModel.saveName()
        advanceUntilIdle()

        assertEquals(1, auth.savedDisplayNames.size)
    }

    @Test
    fun `a name the server refuses keeps the error of the server for the field`() = runTest {
        val refused = DomainError.Api(
            status = 400,
            code = "INVALID_DISPLAY_NAME",
            message = "Check your name.",
            fieldErrors = mapOf("displayName" to "Use 1 to 50 characters."),
        )
        auth.updateDisplayNameFailure = refused
        val viewModel = UserSettingsViewModel(auth)
        viewModel.onNameChange("An")

        viewModel.saveName()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(NameError.Refused(refused), state.nameError)
        assertFalse(state.savingName)
        // The text stays in the field, and the saved name did not change.
        assertEquals("An", state.name)
        assertNull(state.savedName)
    }

    @Test
    fun `a save with no answer says so and can be tried again`() = runTest {
        auth.updateDisplayNameFailure = DomainError.Network
        val viewModel = UserSettingsViewModel(auth)
        viewModel.onNameChange("An")

        viewModel.saveName()
        advanceUntilIdle()

        assertEquals(NameError.Failed, viewModel.uiState.value.nameError)
        assertTrue(viewModel.uiState.value.canSaveName)

        auth.updateDisplayNameFailure = null
        viewModel.saveName()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.nameError)
        assertEquals("An", viewModel.uiState.value.savedName)
    }

    @Test
    fun `typing removes the error of the last save`() = runTest {
        auth.updateDisplayNameFailure = DomainError.Network
        val viewModel = UserSettingsViewModel(auth)
        viewModel.onNameChange("An")
        viewModel.saveName()
        advanceUntilIdle()

        viewModel.onNameChange("Anh")

        assertNull(viewModel.uiState.value.nameError)
    }

    // --- Sign out -------------------------------------------------------------------------------

    @Test
    fun `sign out ends the session`() = runTest {
        val viewModel = UserSettingsViewModel(auth)

        viewModel.signOut()
        advanceUntilIdle()

        assertEquals(1, auth.signOuts)
        assertNull(auth.user.value)
    }

    /** The email stays on screen until the Sign in screen replaces this one. */
    @Test
    fun `the email stays after the session ends`() = runTest {
        val viewModel = UserSettingsViewModel(auth)

        viewModel.signOut()
        advanceUntilIdle()

        assertEquals("an@example.com", viewModel.uiState.value.email)
        assertEquals(AuthNotice.SignedOut, auth.pendingNotice.value)
    }

    @Test
    fun `sign out with no session leaves no notice`() = runTest {
        auth.setUser(null)
        val viewModel = UserSettingsViewModel(auth)

        viewModel.signOut()
        advanceUntilIdle()

        assertNull(auth.pendingNotice.value)
    }

    // --- Delete account. These tests moved here from ProfileViewModelTest with the code. ---------

    @Test
    fun `the actions are off while the delete runs`() = runTest {
        auth.deleteAccountGate = CompletableDeferred()
        val viewModel = UserSettingsViewModel(auth)

        viewModel.deleteAccount()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.deleting)
        assertFalse(viewModel.uiState.value.deleteFailed)
    }

    /** Nothing turns the actions on again. The session is gone, so this screen leaves. */
    @Test
    fun `a delete that works ends the session and keeps the actions off`() = runTest {
        val viewModel = UserSettingsViewModel(auth)

        viewModel.deleteAccount()
        advanceUntilIdle()

        assertEquals(1, auth.deleteAccountCalls)
        assertNull(auth.user.value)
        assertEquals(AuthNotice.AccountDeleted, auth.pendingNotice.value)
        assertTrue(viewModel.uiState.value.deleting)
        assertFalse(viewModel.uiState.value.deleteFailed)
    }

    @Test
    fun `a delete that fails says so and can be tried again`() = runTest {
        auth.deleteAccountResult = AppResult.Failure(DomainError.Network)
        val viewModel = UserSettingsViewModel(auth)

        viewModel.deleteAccount()
        advanceUntilIdle()

        assertEquals(signedIn.copy(deleteFailed = true), viewModel.uiState.value)
        assertEquals("an@example.com", auth.user.value?.email)

        auth.deleteAccountResult = AppResult.Success(Unit)
        viewModel.deleteAccount()
        advanceUntilIdle()

        assertEquals(2, auth.deleteAccountCalls)
        assertFalse(viewModel.uiState.value.deleteFailed)
        assertNull(auth.user.value)
    }

    /**
     * The first User settings screen was left while its delete ran. The request continues in the
     * repository, and this screen opens during it.
     */
    @Test
    fun `a screen that opens during a delete has the actions off`() = runTest {
        auth.setDeletingAccount(true)
        val viewModel = UserSettingsViewModel(auth)

        assertTrue(viewModel.uiState.value.deleting)

        viewModel.deleteAccount()
        advanceUntilIdle()

        assertEquals(0, auth.deleteAccountCalls)
        assertTrue(viewModel.uiState.value.deleting)
        assertFalse(viewModel.uiState.value.deleteFailed)
    }

    @Test
    fun `a screen that opens during a delete says so when the delete fails`() = runTest {
        auth.setDeletingAccount(true)
        val viewModel = UserSettingsViewModel(auth)
        advanceUntilIdle()

        auth.setDeletingAccount(false)
        advanceUntilIdle()

        assertEquals(signedIn.copy(deleteFailed = true), viewModel.uiState.value)
    }

    @Test
    fun `a second tap while the delete runs sends one request`() = runTest {
        auth.deleteAccountGate = CompletableDeferred()
        val viewModel = UserSettingsViewModel(auth)

        viewModel.deleteAccount()
        viewModel.deleteAccount()
        advanceUntilIdle()

        assertEquals(1, auth.deleteAccountCalls)
    }
}
