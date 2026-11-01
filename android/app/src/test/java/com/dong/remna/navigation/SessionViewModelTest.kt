package com.dong.remna.navigation

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.analysis.PendingScreenshot
import com.dong.remna.core.domain.analysis.PersistedFlow
import com.dong.remna.core.domain.analysis.ScreenshotMimeType
import com.dong.remna.core.domain.auth.SessionRestoration
import com.dong.remna.core.testing.AuthFixtures
import com.dong.remna.core.testing.FakeAnalysisFlowRepository
import com.dong.remna.core.testing.FakeAuthRepository
import com.dong.remna.core.testing.FakeSavedItemsRepository
import com.dong.remna.core.testing.FakeUsageRepository
import com.dong.remna.core.testing.SavedItemFixtures
import com.dong.remna.core.testing.ScriptedBilling
import com.dong.remna.core.testing.UsageFixtures
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class SessionViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val auth = FakeAuthRepository()
    private val savedItems = FakeSavedItemsRepository()
    private val flow = FakeAnalysisFlowRepository(
        PersistedFlow(
            pendingScreenshot = PendingScreenshot(
                uri = "file:///cache/staged.png",
                name = "staged.png",
                mimeType = ScreenshotMimeType.Png,
                idempotencyKey = "11111111-1111-4111-8111-111111111111",
            ),
        ),
    )

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val usage = FakeUsageRepository(UsageFixtures.free)

    private val billing = ScriptedBilling()

    private fun viewModel() = SessionViewModel(auth, savedItems, flow, usage, billing)

    @Test
    fun `it is loading until the stored session has been read`() = runTest(dispatcher) {
        auth.setRestored(false)

        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(SessionState.Loading, viewModel.state.value)
        assertEquals(0, flow.discardLocalCalls)
    }

    @Test
    fun `a startup read failure keeps local data and does not sync purchases`() = runTest(dispatcher) {
        auth.setRestoration(SessionRestoration.Failed)
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(SessionState.RestoreFailed, viewModel.state.value)
        assertEquals(0, flow.discardLocalCalls)
        assertEquals(0, savedItems.clearCalls)
        assertEquals(UsageFixtures.free, usage.usage.value)
        assertEquals(0, billing.restoreCalls)
    }

    @Test
    fun `retrying a failed restore keeps the draft until the session is known`() = runTest(dispatcher) {
        auth.setRestoration(SessionRestoration.Failed)
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.retryRestore()
        assertEquals(1, auth.restoreCalls)

        auth.setRestoration(SessionRestoration.Loading)
        advanceUntilIdle()
        assertEquals(SessionState.Loading, viewModel.state.value)
        assertEquals(0, flow.discardLocalCalls)

        auth.setUser(AuthFixtures.user)
        auth.setRestoration(SessionRestoration.Ready)
        advanceUntilIdle()
        assertEquals(SessionState.SignedIn(AuthFixtures.user.id), viewModel.state.value)
        assertEquals(0, flow.discardLocalCalls)
        assertEquals(0, savedItems.clearCalls)
        assertEquals(1, billing.restoreCalls)
        viewModel.retryRestore()
        assertEquals(1, auth.restoreCalls)
    }

    @Test
    fun `a stored session is signed in and keeps the local data`() = runTest(dispatcher) {
        auth.setUser(AuthFixtures.user)

        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(SessionState.SignedIn(AuthFixtures.user.id), viewModel.state.value)
        assertEquals(0, savedItems.clearCalls)
        assertEquals(0, flow.discardLocalCalls)
    }

    /** The session can have ended while the app was not running, so a signed-out start deletes too. */
    @Test
    fun `a start with no session is signed out and deletes the local data`() = runTest(dispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(SessionState.SignedOut, viewModel.state.value)
        assertEquals(1, savedItems.clearCalls)
        assertEquals(1, flow.discardLocalCalls)
    }

    @Test
    fun `signing out deletes the list and the draft of that user`() = runTest(dispatcher) {
        auth.setUser(AuthFixtures.user)
        savedItems.refreshed = listOf(SavedItemFixtures.event("1"))
        savedItems.refresh()
        val viewModel = viewModel()
        advanceUntilIdle()

        auth.logOut()
        advanceUntilIdle()

        assertEquals(SessionState.SignedOut, viewModel.state.value)
        assertEquals(emptyList<String>(), savedItems.items.value.map { it.id })
        assertEquals(PersistedFlow(), flow.flow.value)
        // The next user of this phone must not see the scans of this one.
        assertNull(usage.usage.value)
    }

    @Test
    fun `the next user is signed in with their own id`() = runTest(dispatcher) {
        auth.setUser(AuthFixtures.user)
        val viewModel = viewModel()
        advanceUntilIdle()
        auth.logOut()
        advanceUntilIdle()

        auth.setUser(AuthFixtures.user.copy(id = "user_2", email = "binh@example.com"))
        advanceUntilIdle()

        assertEquals(SessionState.SignedIn("user_2"), viewModel.state.value)
        assertEquals(1, savedItems.clearCalls)
    }

    /** A `StateFlow` keeps only its newest value, so the signed-out state between two users can be missed. */
    @Test
    fun `a different user with no signed-out state in between still deletes the local data`() = runTest(dispatcher) {
        auth.setUser(AuthFixtures.user)
        savedItems.refreshed = listOf(SavedItemFixtures.event("1"))
        savedItems.refresh()
        val viewModel = viewModel()
        advanceUntilIdle()

        auth.setUser(AuthFixtures.user.copy(id = "user_2", email = "binh@example.com"))
        advanceUntilIdle()

        assertEquals(SessionState.SignedIn("user_2"), viewModel.state.value)
        assertEquals(emptyList<String>(), savedItems.items.value.map { it.id })
        assertEquals(1, flow.discardLocalCalls)
    }

    @Test
    fun `the same user again keeps the local data`() = runTest(dispatcher) {
        auth.setUser(AuthFixtures.user)
        val viewModel = viewModel()
        advanceUntilIdle()

        // A refresh publishes the same user again, with the same id.
        auth.setUser(AuthFixtures.user.copy(hasGoogle = true))
        advanceUntilIdle()

        assertEquals(SessionState.SignedIn(AuthFixtures.user.id), viewModel.state.value)
        assertEquals(0, savedItems.clearCalls)
        assertEquals(0, flow.discardLocalCalls)
    }

    // --- Purchase sync: one Billing.restore() per signed-in session. ------------------------------

    @Test
    fun `a signed-in session sends the purchases once`() = runTest(dispatcher) {
        auth.setUser(AuthFixtures.user)

        viewModel()
        advanceUntilIdle()

        assertEquals(1, billing.restoreCalls)
    }

    @Test
    fun `a signed-out start sends no purchases`() = runTest(dispatcher) {
        viewModel()
        advanceUntilIdle()

        assertEquals(0, billing.restoreCalls)
    }

    @Test
    fun `the same user again does not send the purchases again`() = runTest(dispatcher) {
        auth.setUser(AuthFixtures.user)
        viewModel()
        advanceUntilIdle()

        auth.setUser(AuthFixtures.user.copy(hasGoogle = true))
        advanceUntilIdle()

        assertEquals(1, billing.restoreCalls)
    }

    @Test
    fun `each new session sends the purchases`() = runTest(dispatcher) {
        auth.setUser(AuthFixtures.user)
        viewModel()
        advanceUntilIdle()

        auth.logOut()
        advanceUntilIdle()
        auth.setUser(AuthFixtures.user)
        advanceUntilIdle()
        auth.setUser(AuthFixtures.user.copy(id = "user_2", email = "binh@example.com"))
        advanceUntilIdle()

        assertEquals(3, billing.restoreCalls)
    }

    /** No message and no crash: the next session tries again. */
    @Test
    fun `a failed sync keeps the session`() = runTest(dispatcher) {
        billing.restoreResult = AppResult.Failure(DomainError.Unreachable)
        auth.setUser(AuthFixtures.user)

        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(SessionState.SignedIn(AuthFixtures.user.id), viewModel.state.value)
        assertEquals(1, billing.restoreCalls)
    }
}
