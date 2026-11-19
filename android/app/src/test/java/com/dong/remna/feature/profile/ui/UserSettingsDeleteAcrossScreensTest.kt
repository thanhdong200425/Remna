package com.dong.remna.feature.profile.ui

import androidx.lifecycle.viewModelScope
import com.dong.remna.core.data.auth.DefaultAuthRepository
import com.dong.remna.core.domain.auth.AuthNotice
import com.dong.remna.core.testing.FakeAppLanguageRepository
import com.dong.remna.core.testing.FakeAuthApi
import com.dong.remna.core.testing.FakeAuthSessionStore
import com.dong.remna.core.testing.FakeConnectivityChecker
import com.dong.remna.core.testing.FakeDeviceIdStore
import com.dong.remna.core.testing.FakePasswordSaver
import com.dong.remna.core.testing.FakeSignUpPasswordStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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
import java.io.IOException

/**
 * The user leaves User settings while Delete account runs, and comes back.
 *
 * These tests use the real repository and not the fake one. The case is about the scope of the
 * repository: the request continues when the first screen and its ViewModel are gone.
 *
 * It was `ProfileDeleteAcrossScreensTest` until 2026-10-14. Delete account moved from the Profile
 * tab to User settings then, with no change of behaviour.
 */
class UserSettingsDeleteAcrossScreensTest {

    private val dispatcher = StandardTestDispatcher()
    private val api = FakeAuthApi()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun TestScope.signedInRepository() = DefaultAuthRepository(
        api = api,
        deviceIds = FakeDeviceIdStore(),
        sessions = FakeAuthSessionStore(),
        passwords = FakeSignUpPasswordStore(),
        passwordSaver = FakePasswordSaver(),
        connectivity = FakeConnectivityChecker(),
        languages = FakeAppLanguageRepository(),
        ioDispatcher = StandardTestDispatcher(testScheduler),
    ).also { it.logIn("an@example.com", "secret") }

    /** Starts the delete on one screen, then leaves that screen while the request waits. */
    private fun TestScope.startDeleteAndLeave(repository: DefaultAuthRepository) {
        api.deleteGate = CompletableDeferred()
        val first = UserSettingsViewModel(repository)
        first.deleteAccount()
        advanceUntilIdle()
        assertEquals(1, api.deleteCalls)
        // What Navigation does when the User settings entry is removed from the back stack.
        first.viewModelScope.cancel()
    }

    @Test
    fun `the new screen has the actions off and cannot send a second request`() = runTest {
        val repository = signedInRepository()
        startDeleteAndLeave(repository)

        val second = UserSettingsViewModel(repository)
        assertTrue(second.uiState.value.deleting)

        second.deleteAccount()
        advanceUntilIdle()

        assertEquals(1, api.deleteCalls)
        assertTrue(second.uiState.value.deleting)
    }

    @Test
    fun `the actions stay off on the new screen when the delete works`() = runTest {
        val repository = signedInRepository()
        startDeleteAndLeave(repository)
        val second = UserSettingsViewModel(repository)

        api.deleteGate?.complete(Unit)
        advanceUntilIdle()

        assertNull(repository.user.value)
        assertEquals(AuthNotice.AccountDeleted, repository.pendingNotice.value)
        assertTrue(second.uiState.value.deleting)
        assertFalse(second.uiState.value.deleteFailed)
    }

    @Test
    fun `the new screen shows the failure and allows another try when the delete fails`() = runTest {
        val repository = signedInRepository()
        api.deleteFailure = IOException("connection reset")
        startDeleteAndLeave(repository)
        val second = UserSettingsViewModel(repository)

        api.deleteGate?.complete(Unit)
        advanceUntilIdle()

        assertEquals(
            UserSettingsUiState(email = "an@example.com", hasPassword = true, deleteFailed = true),
            second.uiState.value,
        )

        api.deleteFailure = null
        second.deleteAccount()
        advanceUntilIdle()

        assertEquals(2, api.deleteCalls)
        assertNull(repository.user.value)
    }
}
