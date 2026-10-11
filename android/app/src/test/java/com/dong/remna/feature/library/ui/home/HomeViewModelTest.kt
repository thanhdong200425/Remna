package com.dong.remna.feature.library.ui.home

import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.analysis.PendingScreenshot
import com.dong.remna.core.domain.analysis.PersistedFlow
import com.dong.remna.core.domain.analysis.ScreenshotMimeType
import com.dong.remna.core.domain.onboarding.ChecklistStep
import com.dong.remna.core.domain.onboarding.OnboardingMilestone
import com.dong.remna.core.testing.FakeAnalysisFlowRepository
import com.dong.remna.core.testing.FakeOnboardingRepository
import com.dong.remna.core.testing.FakeSavedItemsRepository
import com.dong.remna.core.testing.SavedItemFixtures
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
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

class HomeViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val flow = FakeAnalysisFlowRepository()
    private val savedItems = FakeSavedItemsRepository()
    private var onboarding = FakeOnboardingRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    /**
     * `stateIn(WhileSubscribed)` produces nothing while nothing collects, so every test subscribes.
     * The collector lives in `backgroundScope`, which `runTest` cancels for us at the end.
     */
    private fun TestScope.viewModel(): HomeViewModel = HomeViewModel(flow, savedItems, onboarding).also {
        backgroundScope.launch(dispatcher) { it.uiState.collect { } }
    }

    @Test
    fun `the list loads once when the screen is created`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(1, savedItems.refreshCalls)
        assertNull(viewModel.uiState.value.error)
    }

    /** Expo's `items.slice(0, 3)`: Home is a preview of the library, not the library. */
    @Test
    fun `only the three newest items reach Home`() = runTest {
        savedItems.refreshed = listOf(
            SavedItemFixtures.event("1"),
            SavedItemFixtures.event("2"),
            SavedItemFixtures.event("3"),
            SavedItemFixtures.event("4"),
        )

        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(listOf("1", "2", "3"), viewModel.uiState.value.recent.map { it.id })
    }

    /** The cache is untouched by a failed refresh, so the rows stay and the message explains why. */
    @Test
    fun `a failed refresh keeps what is on screen`() = runTest {
        savedItems.refreshed = listOf(SavedItemFixtures.event("1"))
        val viewModel = viewModel()
        advanceUntilIdle()

        savedItems.refreshFailure = DomainError.Network
        viewModel.refresh()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf("1"), state.recent.map { it.id })
        assertEquals(DomainError.Network, state.error)
    }

    @Test
    fun `a later success clears the error`() = runTest {
        savedItems.refreshFailure = DomainError.Network
        val viewModel = viewModel()
        advanceUntilIdle()

        savedItems.refreshFailure = null
        viewModel.refresh()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.error)
    }

    /**
     * The empty card is Expo's `!loading && items.length === 0`, not "the list is empty". Showing
     * it during the first load would flash "nothing saved yet" at someone who has saved plenty.
     */
    @Test
    fun `the empty card waits for the first load to finish`() = runTest {
        val viewModel = viewModel()

        assertFalse(viewModel.uiState.value.showEmptyCard)

        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.showEmptyCard)
    }

    @Test
    fun `an item on screen hides the empty card`() = runTest {
        savedItems.refreshed = listOf(SavedItemFixtures.word("1"))
        val viewModel = viewModel()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.showEmptyCard)
    }

    /** Home's other job: Resume draft, which M1 and M2 already own. */
    @Test
    fun `a flow in progress offers resume`() = runTest {
        flow.flow.value = PersistedFlow(
            pendingScreenshot = PendingScreenshot(
                uri = "file:///cache/staged.png",
                name = "staged.png",
                mimeType = ScreenshotMimeType.Png,
                idempotencyKey = "11111111-1111-4111-8111-111111111111",
            ),
        )
        val viewModel = viewModel()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.canResumeDraft)
    }

    @Test
    fun `a new install shows the checklist with nothing done`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(emptySet<ChecklistStep>(), viewModel.uiState.value.checklist)
    }

    @Test
    fun `a reached milestone shows its step as done`() = runTest {
        onboarding = FakeOnboardingRepository(setOf(OnboardingMilestone.SampleTried))
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(setOf(ChecklistStep.TrySample), viewModel.uiState.value.checklist)
    }

    @Test
    fun `hide removes the checklist and records it`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.hideChecklist()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.checklist)
        assertEquals(listOf(OnboardingMilestone.ChecklistHidden), onboarding.marked)
    }

    @Test
    fun `the checklist goes away once every step is done`() = runTest {
        onboarding = FakeOnboardingRepository(
            setOf(
                OnboardingMilestone.SampleTried,
                OnboardingMilestone.SharedFromAnotherApp,
                OnboardingMilestone.SavedOwnItem,
            ),
        )
        val viewModel = viewModel()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.checklist)
    }
}
