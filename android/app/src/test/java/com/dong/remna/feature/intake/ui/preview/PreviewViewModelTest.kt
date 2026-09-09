package com.dong.remna.feature.intake.ui.preview

import app.cash.turbine.test
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.analysis.AnalyzeOutcome
import com.dong.remna.core.domain.analysis.DraftAnalysis
import com.dong.remna.core.domain.analysis.PendingScreenshot
import com.dong.remna.core.domain.analysis.PersistedFlow
import com.dong.remna.core.domain.analysis.ScreenshotMimeType
import com.dong.remna.core.domain.calendar.CalendarDraft
import com.dong.remna.core.domain.vocabulary.VocabularyDraft
import com.dong.remna.core.testing.FakeAnalysisFlowRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/**
 * Where Preview sends the user, and what it shows when it cannot send them anywhere.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PreviewViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val screenshot = PendingScreenshot(
        uri = "file:///cache/screenshots/a.png",
        name = "a.png",
        mimeType = ScreenshotMimeType.Png,
        idempotencyKey = "11111111-1111-4111-8111-111111111111",
    )

    private fun repository() = FakeAnalysisFlowRepository(PersistedFlow(pendingScreenshot = screenshot))

    @Test
    fun `the staged screenshot reaches the screen`() = runTest {
        val viewModel = PreviewViewModel(repository())

        viewModel.uiState.test {
            skipItems(1) // The empty first frame, before the flow has been read.
            assertEquals(screenshot.uri, awaitItem().screenshotUri)
        }
    }

    @Test
    fun `a calendar draft goes to the draft form`() = runTest {
        val repository = repository()
        repository.analyzeResult = AppResult.Success(
            AnalyzeOutcome.Draft(
                DraftAnalysis.Calendar(
                    analysisId = "an_1",
                    expiresAt = "2026-09-10T00:00:00.000Z",
                    draft = CalendarDraft(title = "Team planning", timeZone = "UTC"),
                ),
            ),
        )
        val viewModel = PreviewViewModel(repository)

        viewModel.events.test {
            viewModel.analyze()
            advanceUntilIdle()
            assertEquals(PreviewEvent.OpenDraft, awaitItem())
        }
        assertFalse(viewModel.uiState.value.analyzing)
    }

    /** A vocabulary screenshot has no card until a word is picked, so it stops at word choice. */
    @Test
    fun `a vocabulary draft goes to word choice, not to the card`() = runTest {
        val repository = repository()
        repository.analyzeResult = AppResult.Success(
            AnalyzeOutcome.Draft(
                DraftAnalysis.Vocabulary(
                    analysisId = "an_2",
                    expiresAt = "2026-09-10T00:00:00.000Z",
                    draft = VocabularyDraft(sourceSentence = "The deal fell through."),
                ),
            ),
        )
        val viewModel = PreviewViewModel(repository)

        viewModel.events.test {
            viewModel.analyze()
            advanceUntilIdle()
            assertEquals(PreviewEvent.OpenChooseWord, awaitItem())
        }
    }

    @Test
    fun `an existing item goes straight to that item`() = runTest {
        val repository = repository()
        repository.analyzeResult = AppResult.Success(
            AnalyzeOutcome.ExistingItem(AnalysisKind.Vocabulary, "voc_7"),
        )
        val viewModel = PreviewViewModel(repository)

        viewModel.events.test {
            viewModel.analyze()
            advanceUntilIdle()
            assertEquals(PreviewEvent.OpenSavedItem(AnalysisKind.Vocabulary, "voc_7"), awaitItem())
        }
    }

    /**
     * The two endings are separate fields, not two severities of one: this state offers another
     * screenshot, never Retry, because the backend has already deleted the upload.
     */
    @Test
    fun `nothing found lands in its own end state rather than as an error`() = runTest {
        val repository = repository()
        val error = DomainError.Api(422, "UNSUPPORTED_SCREENSHOT", "No event or word here.")
        repository.analyzeResult = AppResult.Failure(error)
        val viewModel = PreviewViewModel(repository)

        viewModel.analyze()
        advanceUntilIdle()

        assertEquals(error, viewModel.uiState.value.nothingFound)
        assertNull(viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.analyzing)
    }

    @Test
    fun `a reachable failure stays retryable`() = runTest {
        val repository = repository()
        repository.analyzeResult = AppResult.Failure(DomainError.Unreachable)
        val viewModel = PreviewViewModel(repository)

        viewModel.analyze()
        advanceUntilIdle()

        assertEquals(DomainError.Unreachable, viewModel.uiState.value.error)
        assertNull(viewModel.uiState.value.nothingFound)
    }

    /** 125 seconds is long enough for an impatient second tap. It must not upload twice. */
    @Test
    fun `tapping analyze while it is already running does nothing`() = runTest {
        val repository = repository()
        val viewModel = PreviewViewModel(repository)

        viewModel.analyze()
        viewModel.analyze()
        advanceUntilIdle()

        assertEquals(1, repository.analyzeCalls)
    }

    @Test
    fun `retrying clears the message from the last attempt`() = runTest {
        val repository = repository()
        repository.analyzeResult = AppResult.Failure(DomainError.Unreachable)
        val viewModel = PreviewViewModel(repository)
        viewModel.analyze()
        advanceUntilIdle()

        repository.analyzeResult = AppResult.Success(
            AnalyzeOutcome.ExistingItem(AnalysisKind.Calendar, "cal_1"),
        )
        viewModel.analyze()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun `cancel throws the flow away and goes home`() = runTest {
        val repository = repository()
        val viewModel = PreviewViewModel(repository)

        viewModel.events.test {
            viewModel.cancel()
            advanceUntilIdle()
            assertEquals(PreviewEvent.GoHome, awaitItem())
        }
        assertEquals(1, repository.rejectCalls)
    }
}
