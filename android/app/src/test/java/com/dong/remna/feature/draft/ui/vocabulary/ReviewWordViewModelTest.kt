package com.dong.remna.feature.draft.ui.vocabulary

import app.cash.turbine.test
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.common.FieldMessage
import com.dong.remna.core.domain.analysis.DraftAnalysis
import com.dong.remna.core.domain.analysis.PersistedFlow
import com.dong.remna.core.domain.analysis.SampleKind
import com.dong.remna.core.domain.analysis.VocabularySelection
import com.dong.remna.core.domain.vocabulary.CandidateOrigin
import com.dong.remna.core.domain.vocabulary.VocabularyCandidate
import com.dong.remna.core.domain.vocabulary.VocabularyCard
import com.dong.remna.core.domain.vocabulary.VocabularyDraft
import com.dong.remna.core.domain.vocabulary.VocabularyField
import com.dong.remna.core.testing.FakeAnalysisFlowRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ReviewWordViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    // --- what arrives on screen ------------------------------------------------------------------

    @Test
    fun `the chosen card and its sentence reach the screen`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(card, state.card)
        assertEquals(SENTENCE, state.sourceSentence)
        assertEquals(emptyMap<VocabularyField, FieldMessage>(), state.errors)
    }

    @Test
    fun `a part of speech the model invented stays selectable`() = runTest {
        val viewModel = viewModel(flowWith(card.copy(partOfSpeech = "interjection")))
        advanceUntilIdle()

        assertEquals(
            listOf("noun", "verb", "adjective", "adverb", "interjection"),
            viewModel.uiState.value.partsOfSpeech,
        )
    }

    @Test
    fun `a vocabulary flow with no word chosen goes to word choice`() = runTest {
        val viewModel = viewModel(
            PersistedFlow(
                analysis = DraftAnalysis.Vocabulary(
                    analysisId = "an_1",
                    expiresAt = EXPIRES_AT,
                    draft = VocabularyDraft(sourceSentence = SENTENCE, candidates = listOf(candidate)),
                ),
            ),
        )

        viewModel.events.test {
            advanceUntilIdle()
            assertEquals(ReviewWordEvent.OpenChooseWord, awaitItem())
        }
    }

    // --- editing --------------------------------------------------------------------------------

    @Test
    fun `every edit is persisted, so Back and Resume return the user's own text`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onCardChange(card.copy(definition = "A doubting attitude."))
        advanceUntilIdle()

        assertEquals(listOf("A doubting attitude."), repository.persistedCards.map { it.definition })
        assertEquals("A doubting attitude.", viewModel.uiState.value.card?.definition)
    }

    @Test
    fun `tapping the chosen part of speech clears it`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.onPartOfSpeechToggle("noun")
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.card?.partOfSpeech)

        viewModel.onPartOfSpeechToggle("verb")
        advanceUntilIdle()
        assertEquals("verb", viewModel.uiState.value.card?.partOfSpeech)
    }

    @Test
    fun `an empty optional field is stored as null, not as an empty string`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onCardChange(card.copy(example = null))
        advanceUntilIdle()

        assertNull(repository.persistedCards.last().example)
    }

    // --- saving ---------------------------------------------------------------------------------

    @Test
    fun `saving with a blank term shows the notice and sends nothing`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith(card.copy(term = "  ")))
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onSave()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.showInvalidNotice)
        assertEquals(FieldMessage.Key.TermRequired, viewModel.uiState.value.errors[VocabularyField.Term])
        assertTrue(repository.confirmedCards.isEmpty())
    }

    @Test
    fun `a successful save carries the item id to the detail screen`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith()).apply {
            confirmVocabularyResult = AppResult.Success("word-7")
        }
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onSave()
            advanceUntilIdle()
            assertEquals(ReviewWordEvent.Saved("word-7"), awaitItem())
            assertEquals(listOf(card), repository.confirmedCards)
        }
    }

    @Test
    fun `a failed save keeps the card on screen with the reason`() = runTest {
        val failure = DomainError.Api(404, "ANALYSIS_NOT_FOUND", "Draft was not found or has expired.")
        val repository = FakeAnalysisFlowRepository(flowWith()).apply {
            confirmVocabularyResult = AppResult.Failure(failure)
        }
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onSave()
        advanceUntilIdle()

        assertEquals(failure, viewModel.uiState.value.error)
        assertEquals(card, viewModel.uiState.value.card)
        assertTrue(!viewModel.uiState.value.saving)
    }

    /**
     * The race this screen has to survive: a confirm empties the flow, and the watcher would read
     * that as "there is nothing here" and send the user Home instead of to the saved word.
     */
    @Test
    fun `an empty flow during a save does not send the user Home`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onSave()
            repository.flow.value = PersistedFlow()
            advanceUntilIdle()

            assertEquals(ReviewWordEvent.Saved("word-1"), awaitItem())
            expectNoEvents()
        }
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
            assertEquals(ReviewWordEvent.Left, awaitItem())
            assertEquals(1, repository.rejectCalls)
        }
    }

    // --- onboarding sample ----------------------------------------------------------------------

    @Test
    fun `saving a sample ends the sample instead of opening the word`() = runTest {
        val viewModel = viewModel(flowWith().copy(sample = SampleKind.Word))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isSample)

        viewModel.events.test {
            viewModel.onSave()
            advanceUntilIdle()
            assertEquals(ReviewWordEvent.SampleFinished(saved = true), awaitItem())
        }
    }

    @Test
    fun `a sample is discarded without the dialog`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith().copy(sample = SampleKind.Word))
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onDiscardRequest()
            advanceUntilIdle()
            assertEquals(ReviewWordEvent.SampleFinished(saved = false), awaitItem())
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
            assertEquals(ReviewWordEvent.Left, awaitItem())
        }
        assertEquals(1, repository.rejectCalls)
    }

    // --- helpers --------------------------------------------------------------------------------

    private fun viewModel(
        flow: PersistedFlow = flowWith(),
        repository: FakeAnalysisFlowRepository = FakeAnalysisFlowRepository(flow),
    ) = ReviewWordViewModel(repository)

    private fun flowWith(value: VocabularyCard = card) = PersistedFlow(
        analysis = DraftAnalysis.Vocabulary(
            analysisId = "an_1",
            expiresAt = EXPIRES_AT,
            draft = VocabularyDraft(sourceSentence = SENTENCE, candidates = listOf(candidate)),
        ),
        vocabularySelection = VocabularySelection(selectedTerm = "skepticism", card = value),
    )

    private companion object {
        const val EXPIRES_AT = "2026-09-10T00:00:00.000Z"
        const val SENTENCE = "The proposal was met with considerable skepticism."

        val card = VocabularyCard(
            term = "skepticism",
            definition = "An attitude of doubt.",
            partOfSpeech = "noun",
            pronunciation = "/ˈskɛptɪsɪzəm/",
            example = "Her skepticism was justified.",
        )

        val candidate = VocabularyCandidate(
            card = card,
            surfaceForm = "skepticism",
            origin = CandidateOrigin.Detected,
        )
    }
}
