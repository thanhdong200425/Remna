package com.dong.remna.feature.draft.ui.switchkind

import app.cash.turbine.test
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.analysis.DraftAnalysis
import com.dong.remna.core.domain.analysis.PendingFinalization
import com.dong.remna.core.domain.analysis.PersistedFlow
import com.dong.remna.core.domain.analysis.SampleKind
import com.dong.remna.core.domain.calendar.CalendarDraft
import com.dong.remna.core.testing.FakeAnalysisFlowRepository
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

class KindSwitcherViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    // --- what the chips offer --------------------------------------------------------------------

    @Test
    fun `a kind the model saw is a chip`() = runTest {
        val viewModel = KindSwitcherViewModel(
            FakeAnalysisFlowRepository(flowWith(alternatives = listOf(AnalysisKind.Vocabulary))),
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.visible)
        assertEquals(AnalysisKind.Calendar, state.choices?.current)
        assertEquals(listOf(AnalysisKind.Vocabulary), state.choices?.chips)
        assertEquals(AnalysisKind.entries - AnalysisKind.Calendar - AnalysisKind.Vocabulary, state.choices?.more)
    }

    @Test
    fun `a kind the model did not see is under More`() = runTest {
        val viewModel = KindSwitcherViewModel(FakeAnalysisFlowRepository(flowWith()))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(emptyList<AnalysisKind>(), state.choices?.chips)
        assertEquals(AnalysisKind.entries - AnalysisKind.Calendar, state.choices?.more)

        viewModel.onMoreClick()
        assertTrue(viewModel.uiState.value.showMore)
        viewModel.onMoreDismiss()
        assertFalse(viewModel.uiState.value.showMore)
    }

    /** The event's id lives only in the flow. A switch would leave it in the calendar with no item. */
    @Test
    fun `the chips are hidden once the draft has an Android event`() = runTest {
        val locked = flowWith().copy(
            pendingFinalization = PendingFinalization(
                analysisId = "an_1",
                androidCalendarId = "1",
                androidEventId = "event-77",
            ),
        )
        val viewModel = KindSwitcherViewModel(FakeAnalysisFlowRepository(locked))
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.visible)
    }

    /** The demo has fixed steps. A switch would leave them for a screen with no demo header. */
    @Test
    fun `the chips are hidden for an onboarding sample`() = runTest {
        val sample = flowWith(alternatives = listOf(AnalysisKind.Vocabulary)).copy(sample = SampleKind.Event)
        val viewModel = KindSwitcherViewModel(FakeAnalysisFlowRepository(sample))
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.visible)
    }

    @Test
    fun `the chips are hidden when there is no draft`() = runTest {
        val viewModel = KindSwitcherViewModel(FakeAnalysisFlowRepository(PersistedFlow()))
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.visible)
        assertNull(viewModel.uiState.value.choices)
    }

    // --- choosing a kind -------------------------------------------------------------------------

    @Test
    fun `a tap on an untouched draft starts the switch at once`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = KindSwitcherViewModel(repository)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onKindClick(AnalysisKind.Vocabulary)
            advanceUntilIdle()

            assertEquals(KindSwitcherEvent.OpenSwitch, awaitItem())
        }
        assertEquals(listOf(AnalysisKind.Vocabulary), repository.requestedKinds)
        assertNull(viewModel.uiState.value.askFor)
    }

    @Test
    fun `a tap on an edited draft asks first, and writes nothing yet`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith().copy(draftEdited = true))
        val viewModel = KindSwitcherViewModel(repository)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onKindClick(AnalysisKind.Vocabulary)
            advanceUntilIdle()

            expectNoEvents()
        }
        assertEquals(AnalysisKind.Vocabulary, viewModel.uiState.value.askFor)
        assertTrue(repository.requestedKinds.isEmpty())
    }

    @Test
    fun `Switch in the question starts the switch`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith().copy(draftEdited = true))
        val viewModel = KindSwitcherViewModel(repository)
        advanceUntilIdle()
        viewModel.onKindClick(AnalysisKind.Vocabulary)

        viewModel.events.test {
            viewModel.onAskConfirm()
            advanceUntilIdle()

            assertEquals(KindSwitcherEvent.OpenSwitch, awaitItem())
        }
        assertEquals(listOf(AnalysisKind.Vocabulary), repository.requestedKinds)
        assertNull(viewModel.uiState.value.askFor)
    }

    @Test
    fun `Keep editing changes nothing`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith().copy(draftEdited = true))
        val viewModel = KindSwitcherViewModel(repository)
        advanceUntilIdle()
        viewModel.onKindClick(AnalysisKind.Vocabulary)

        viewModel.events.test {
            viewModel.onAskDismiss()
            advanceUntilIdle()

            expectNoEvents()
        }
        assertNull(viewModel.uiState.value.askFor)
        assertTrue(repository.requestedKinds.isEmpty())
        assertNull(repository.flow.value.pendingKindSwitch)
    }

    /** The sheet closes on a choice, whether or not the question follows it. */
    @Test
    fun `a choice from the More sheet closes the sheet`() = runTest {
        val viewModel = KindSwitcherViewModel(FakeAnalysisFlowRepository(flowWith().copy(draftEdited = true)))
        advanceUntilIdle()
        viewModel.onMoreClick()

        viewModel.onKindClick(AnalysisKind.Vocabulary)

        assertFalse(viewModel.uiState.value.showMore)
        assertEquals(AnalysisKind.Vocabulary, viewModel.uiState.value.askFor)
    }

    @Test
    fun `two quick taps open the switch screen once`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = KindSwitcherViewModel(repository)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onKindClick(AnalysisKind.Vocabulary)
            viewModel.onKindClick(AnalysisKind.Vocabulary)
            advanceUntilIdle()

            assertEquals(KindSwitcherEvent.OpenSwitch, awaitItem())
            expectNoEvents()
        }
        assertEquals(1, repository.requestedKinds.size)
    }

    @Test
    fun `a kind that could not be written down opens nothing, and can be tapped again`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        repository.requestKindSwitchResult =
            AppResult.Failure(DomainError.Unknown(IllegalStateException("disk full")))
        val viewModel = KindSwitcherViewModel(repository)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onKindClick(AnalysisKind.Vocabulary)
            advanceUntilIdle()
            expectNoEvents()

            repository.requestKindSwitchResult = AppResult.Success(Unit)
            viewModel.onKindClick(AnalysisKind.Vocabulary)
            advanceUntilIdle()
            assertEquals(KindSwitcherEvent.OpenSwitch, awaitItem())
        }
    }

    // --- helpers ---------------------------------------------------------------------------------

    private fun flowWith(alternatives: List<AnalysisKind> = emptyList()) = PersistedFlow(
        analysis = DraftAnalysis.Calendar(
            analysisId = "an_1",
            expiresAt = "2026-09-10T00:00:00.000Z",
            alternativeKinds = alternatives,
            draft = CalendarDraft(title = "Team planning", timeZone = "UTC"),
        ),
    )
}
