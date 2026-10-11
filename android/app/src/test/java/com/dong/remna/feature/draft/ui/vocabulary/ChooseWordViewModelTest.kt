package com.dong.remna.feature.draft.ui.vocabulary

import app.cash.turbine.test
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.common.SentenceSegment
import com.dong.remna.core.domain.analysis.DraftAnalysis
import com.dong.remna.core.domain.analysis.PersistedFlow
import com.dong.remna.core.domain.analysis.SampleKind
import com.dong.remna.core.domain.calendar.CalendarDraft
import com.dong.remna.core.domain.vocabulary.CandidateOrigin
import com.dong.remna.core.domain.vocabulary.VocabularyCandidate
import com.dong.remna.core.domain.vocabulary.VocabularyCard
import com.dong.remna.core.domain.vocabulary.VocabularyDraft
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

class ChooseWordViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    // --- what arrives on screen ------------------------------------------------------------------

    @Test
    fun `the sentence reaches the screen split around its candidates`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(
            listOf("proposal", "skepticism"),
            state.segments.filterIsInstance<SentenceSegment.Candidate>().map { it.candidate.card.term },
        )
        assertEquals(2, state.candidateCount)
        assertNull(state.selected)
        assertFalse(state.canContinue)
    }

    /** The one Expo ignores: a word that is not in the sentence has nowhere to be tapped. */
    @Test
    fun `a candidate missing from the sentence comes back for its own chip`() = runTest {
        val typed = candidate("quorum", origin = CandidateOrigin.Typed)
        val viewModel = viewModel(flowWith(draft(candidates = listOf(proposal, typed))))
        advanceUntilIdle()

        assertEquals(listOf(typed), viewModel.uiState.value.unmatched)
    }

    @Test
    fun `a calendar analysis leaves immediately`() = runTest {
        val calendar = PersistedFlow(
            analysis = DraftAnalysis.Calendar(
                analysisId = "an_1",
                expiresAt = EXPIRES_AT,
                draft = CalendarDraft(title = "Team planning", timeZone = "UTC"),
            ),
        )
        val viewModel = viewModel(calendar)

        viewModel.events.test {
            advanceUntilIdle()
            assertEquals(ChooseWordEvent.Left, awaitItem())
        }
    }

    // --- choosing -------------------------------------------------------------------------------

    @Test
    fun `tapping a word selects it without asking the server`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onChoose(skepticism)
        advanceUntilIdle()

        assertEquals(listOf(skepticism), repository.selectedCandidates)
        assertTrue(repository.submittedTerms.isEmpty())
        assertEquals(skepticism, viewModel.uiState.value.selected)
        assertTrue(viewModel.uiState.value.canContinue)
    }

    @Test
    fun `Continue does nothing until a word is chosen`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onContinue()
            advanceUntilIdle()
            expectNoEvents()

            viewModel.onChoose(proposal)
            advanceUntilIdle()
            viewModel.onContinue()
            advanceUntilIdle()
            assertEquals(ChooseWordEvent.OpenReview, awaitItem())
        }
    }

    // --- the typed word -------------------------------------------------------------------------

    @Test
    fun `an empty field is refused here rather than at the server`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onTypedTermChange("   ")
        viewModel.onLookUp()
        advanceUntilIdle()

        assertEquals(TermProblem.Empty, viewModel.uiState.value.termProblem)
        assertTrue(repository.submittedTerms.isEmpty())
    }

    @Test
    fun `a word the server defines opens the review card`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onTypedTermChange("  quorum  ")
            viewModel.onLookUp()
            advanceUntilIdle()

            assertEquals(ChooseWordEvent.OpenReview, awaitItem())
            assertEquals(listOf("quorum"), repository.submittedTerms)
            assertEquals("", viewModel.uiState.value.typedTerm)
        }
    }

    @Test
    fun `a word the server does not select keeps the user here and says so`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith()).apply {
            submitTermResult = AppResult.Success(false)
        }
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onTypedTermChange("quorum")
            viewModel.onLookUp()
            advanceUntilIdle()

            expectNoEvents()
            assertEquals(TermProblem.NotSelected, viewModel.uiState.value.termProblem)
            assertFalse(viewModel.uiState.value.looking)
        }
    }

    @Test
    fun `a failed lookup shows the server's own message`() = runTest {
        val failure = DomainError.Api(422, "TERM_NOT_DEFINABLE", "Check the spelling and try again.")
        val repository = FakeAnalysisFlowRepository(flowWith()).apply {
            submitTermResult = AppResult.Failure(failure)
        }
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onTypedTermChange("qqqq")
        viewModel.onLookUp()
        advanceUntilIdle()

        assertEquals(failure, viewModel.uiState.value.error)
        assertNull(viewModel.uiState.value.termProblem)
    }

    // --- discarding -----------------------------------------------------------------------------

    @Test
    fun `discard asks first, then clears the flow and leaves`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onDiscardRequest()
        assertTrue(viewModel.uiState.value.showDiscardDialog)
        assertEquals(0, repository.rejectCalls)

        viewModel.events.test {
            viewModel.onDiscardConfirm()
            advanceUntilIdle()
            assertEquals(ChooseWordEvent.Left, awaitItem())
            assertEquals(1, repository.rejectCalls)
        }
    }

    /** The same latch as on the calendar draft: the switch screen owns the navigation from here. */
    @Test
    fun `nothing navigates from here once a kind switch has started`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onSwitchKindStarted()
            repository.flow.value = PersistedFlow(
                analysis = DraftAnalysis.Calendar(
                    analysisId = "an_1",
                    expiresAt = EXPIRES_AT,
                    draft = CalendarDraft(title = "Team planning", timeZone = "UTC"),
                ),
            )
            advanceUntilIdle()

            expectNoEvents()
        }
    }

    // --- onboarding sample ----------------------------------------------------------------------

    @Test
    fun `a sample is discarded without the dialog`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith().copy(sample = SampleKind.Word))
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isSample)

        viewModel.events.test {
            viewModel.onDiscardRequest()
            advanceUntilIdle()
            assertEquals(ChooseWordEvent.SampleDiscarded, awaitItem())
        }
        assertEquals(1, repository.rejectCalls)
    }

    @Test
    fun `skipping the demo discards the sample and leaves, without the share guide`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith().copy(sample = SampleKind.Word))
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onSkipDemo()
            advanceUntilIdle()
            assertEquals(ChooseWordEvent.Left, awaitItem())
        }
        assertEquals(1, repository.rejectCalls)
    }

    /** The real reject empties the flow. The watcher must not answer that with a second event. */
    @Test
    fun `discarding sends one event even when the flow empties first`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onDiscardConfirm()
            repository.flow.value = PersistedFlow()
            advanceUntilIdle()
            assertEquals(ChooseWordEvent.Left, awaitItem())
            expectNoEvents()
        }
    }

    // --- helpers --------------------------------------------------------------------------------

    private fun viewModel(
        flow: PersistedFlow = flowWith(),
        repository: FakeAnalysisFlowRepository = FakeAnalysisFlowRepository(flow),
    ) = ChooseWordViewModel(repository)

    private fun flowWith(value: VocabularyDraft = draft()) = PersistedFlow(
        analysis = DraftAnalysis.Vocabulary(analysisId = "an_1", expiresAt = EXPIRES_AT, draft = value),
    )

    private fun draft(candidates: List<VocabularyCandidate> = listOf(proposal, skepticism)) =
        VocabularyDraft(sourceSentence = SENTENCE, candidates = candidates)

    private companion object {
        const val EXPIRES_AT = "2026-09-10T00:00:00.000Z"
        const val SENTENCE = "The proposal was met with considerable skepticism."

        fun candidate(term: String, origin: CandidateOrigin = CandidateOrigin.Detected) = VocabularyCandidate(
            card = VocabularyCard(term = term, definition = "A definition of $term."),
            surfaceForm = term,
            origin = origin,
        )

        val proposal = candidate("proposal")
        val skepticism = candidate("skepticism")
    }
}
