package com.dong.remna.feature.library.ui.home

import com.dong.remna.core.common.DomainError
import com.dong.remna.core.common.LibraryFilter
import com.dong.remna.core.common.UpcomingDay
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
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

class HomeViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val flow = FakeAnalysisFlowRepository()
    private val savedItems = FakeSavedItemsRepository()
    private var onboarding = FakeOnboardingRepository()

    /**
     * 10:00 on 2026-09-08 in the zone of the fixtures. The event of the fixtures started an hour
     * before, so it is not "up next" unless a test gives it a later start. A `var`, because one
     * test moves the time.
     */
    private var now: Instant = Instant.parse("2026-09-08T03:00:00Z")
    private val clock = object : Clock() {
        override fun instant(): Instant = now
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId?): Clock = this
    }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    /**
     * `stateIn(WhileSubscribed)` produces nothing while nothing collects, so every test subscribes.
     * The collector lives in `backgroundScope`, which `runTest` cancels for us at the end.
     */
    private fun TestScope.viewModel(): HomeViewModel = HomeViewModel(flow, savedItems, onboarding, clock).also {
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

    @Test
    fun `up next has the items that are still to come, the soonest first`() = runTest {
        savedItems.refreshed = listOf(
            SavedItemFixtures.word("1"),
            SavedItemFixtures.event("2", startAt = "2026-09-10T02:00:00.000Z"),
            SavedItemFixtures.reminder("3", date = LocalDate(2026, 9, 8), time = LocalTime(18, 0)),
            SavedItemFixtures.event("4"),
        )

        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf("3", "2"), state.upNext.map { it.item.id })
        assertEquals(listOf(UpcomingDay.Today, UpcomingDay.Later), state.upNext.map { it.day })
        // The newest items are still in the state, and Home does not show them.
        assertFalse(state.showRecent)
    }

    @Test
    fun `up next shows three rows at most`() = runTest {
        savedItems.refreshed = (1..4).map { SavedItemFixtures.event("$it", startAt = "2026-09-1${it}T02:00:00.000Z") }

        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(listOf("1", "2", "3"), viewModel.uiState.value.upNext.map { it.item.id })
    }

    /** A user who saves only words, places or notes still sees rows of their own on Home. */
    @Test
    fun `recently saved takes the place of up next when nothing is up next`() = runTest {
        savedItems.refreshed = listOf(
            SavedItemFixtures.word("1"),
            SavedItemFixtures.place("2"),
            // In the past, and a task with no due date: neither one is "up next".
            SavedItemFixtures.event("3"),
            SavedItemFixtures.task("4", dueDate = null, dueTime = null),
        )

        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.upNext.isEmpty())
        assertTrue(state.showRecent)
        assertEquals(listOf("1", "2", "3"), state.recent.map { it.id })
    }

    /** Neither section, and no placeholder: the checklist and the tiles are what a new user sees. */
    @Test
    fun `nothing saved shows neither section`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.upNext.isEmpty())
        assertFalse(state.showRecent)
    }

    /**
     * The clock is read each time a state is made, and every return to Home makes one. So "Up
     * next" is right again after the user comes back, with no timer.
     */
    @Test
    fun `an event that has started leaves up next at the next refresh`() = runTest {
        savedItems.refreshed = listOf(SavedItemFixtures.event("1", startAt = "2026-09-08T04:00:00.000Z"))
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(listOf("1"), viewModel.uiState.value.upNext.map { it.item.id })

        now = Instant.parse("2026-09-08T04:01:00Z")
        viewModel.refresh()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.upNext.isEmpty())
        assertTrue(state.showRecent)
    }

    @Test
    fun `a Library tile has the number of saved items of its kind, and All has every item`() = runTest {
        savedItems.refreshed = listOf(
            SavedItemFixtures.word("1"),
            SavedItemFixtures.word("2"),
            SavedItemFixtures.event("3"),
            SavedItemFixtures.note("4"),
        )

        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(4, state.count(LibraryFilter.All))
        assertEquals(2, state.count(LibraryFilter.Vocabulary))
        assertEquals(1, state.count(LibraryFilter.Calendar))
        assertEquals(1, state.count(LibraryFilter.Note))
        assertEquals(0, state.count(LibraryFilter.Place))
    }

    @Test
    fun `nothing saved counts zero on every tile`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(List(LibraryFilter.entries.size) { 0 }, LibraryFilter.entries.map(viewModel.uiState.value::count))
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
