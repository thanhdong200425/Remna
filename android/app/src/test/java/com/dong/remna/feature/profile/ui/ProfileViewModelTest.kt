package com.dong.remna.feature.profile.ui

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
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

class ProfileViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val auth = FakeAuthRepository().apply { setUser(AuthFixtures.user) }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the screen shows the email of the session`() = runTest {
        val viewModel = ProfileViewModel(auth)

        assertEquals(ProfileUiState(email = "an@example.com"), viewModel.uiState.value)
    }

    @Test
    fun `sign out ends the session`() = runTest {
        val viewModel = ProfileViewModel(auth)

        viewModel.signOut()
        advanceUntilIdle()

        assertEquals(1, auth.signOuts)
        assertNull(auth.user.value)
    }

    /** The email stays on screen until the Sign in screen replaces this one. */
    @Test
    fun `the email stays after the session ends`() = runTest {
        val viewModel = ProfileViewModel(auth)

        viewModel.signOut()
        advanceUntilIdle()

        assertEquals("an@example.com", viewModel.uiState.value.email)
    }

    @Test
    fun `the actions are off while the delete runs`() = runTest {
        auth.deleteAccountGate = CompletableDeferred()
        val viewModel = ProfileViewModel(auth)

        viewModel.deleteAccount()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.deleting)
        assertFalse(viewModel.uiState.value.deleteFailed)
    }

    /** Nothing turns the actions on again. The session is gone, so this screen leaves. */
    @Test
    fun `a delete that works ends the session and keeps the actions off`() = runTest {
        val viewModel = ProfileViewModel(auth)

        viewModel.deleteAccount()
        advanceUntilIdle()

        assertEquals(1, auth.deleteAccountCalls)
        assertNull(auth.user.value)
        assertTrue(viewModel.uiState.value.deleting)
        assertFalse(viewModel.uiState.value.deleteFailed)
    }

    @Test
    fun `a delete that fails says so and can be tried again`() = runTest {
        auth.deleteAccountResult = AppResult.Failure(DomainError.Network)
        val viewModel = ProfileViewModel(auth)

        viewModel.deleteAccount()
        advanceUntilIdle()

        assertEquals(ProfileUiState(email = "an@example.com", deleteFailed = true), viewModel.uiState.value)
        assertEquals("an@example.com", auth.user.value?.email)

        auth.deleteAccountResult = AppResult.Success(Unit)
        viewModel.deleteAccount()
        advanceUntilIdle()

        assertEquals(2, auth.deleteAccountCalls)
        assertFalse(viewModel.uiState.value.deleteFailed)
        assertNull(auth.user.value)
    }

    /**
     * The first Profile screen was left while its delete ran. The request continues in the
     * repository, and this screen opens during it.
     */
    @Test
    fun `a screen that opens during a delete has the actions off`() = runTest {
        auth.setDeletingAccount(true)
        val viewModel = ProfileViewModel(auth)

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
        val viewModel = ProfileViewModel(auth)
        advanceUntilIdle()

        auth.setDeletingAccount(false)
        advanceUntilIdle()

        assertEquals(ProfileUiState(email = "an@example.com", deleteFailed = true), viewModel.uiState.value)
    }

    @Test
    fun `a second tap while the delete runs sends one request`() = runTest {
        auth.deleteAccountGate = CompletableDeferred()
        val viewModel = ProfileViewModel(auth)

        viewModel.deleteAccount()
        viewModel.deleteAccount()
        advanceUntilIdle()

        assertEquals(1, auth.deleteAccountCalls)
    }
}
