package com.dong.remna.feature.intake.ui.preview

import app.cash.turbine.test
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.analysis.AnalyzeOutcome
import com.dong.remna.core.domain.analysis.DraftAnalysis
import com.dong.remna.core.domain.analysis.PendingScreenshot
import com.dong.remna.core.domain.analysis.PersistedFlow
import com.dong.remna.core.domain.analysis.SampleKind
import com.dong.remna.core.domain.analysis.ScreenshotMimeType
import com.dong.remna.core.domain.calendar.CalendarDraft
import com.dong.remna.core.domain.vocabulary.VocabularyDraft
import com.dong.remna.core.testing.FakeAnalysisFlowRepository
import com.dong.remna.core.testing.FakeUsageRepository
import com.dong.remna.core.testing.UsageFixtures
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
        val viewModel = PreviewViewModel(repository(), FakeUsageRepository())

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
        val viewModel = PreviewViewModel(repository, FakeUsageRepository())

        viewModel.events.test {
            viewModel.analyze()
            advanceUntilIdle()
            assertEquals(PreviewEvent.OpenDraft(AnalysisKind.Calendar), awaitItem())
        }
        assertFalse(viewModel.uiState.value.analyzing)
    }

    /** The event carries the kind. The nav host opens the first screen of that kind. */
    @Test
    fun `a vocabulary draft opens the screen of its own kind`() = runTest {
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
        val viewModel = PreviewViewModel(repository, FakeUsageRepository())

        viewModel.events.test {
            viewModel.analyze()
            advanceUntilIdle()
            assertEquals(PreviewEvent.OpenDraft(AnalysisKind.Vocabulary), awaitItem())
        }
    }

    @Test
    fun `an existing item goes straight to that item`() = runTest {
        val repository = repository()
        repository.analyzeResult = AppResult.Success(
            AnalyzeOutcome.ExistingItem(AnalysisKind.Vocabulary, "voc_7"),
        )
        val viewModel = PreviewViewModel(repository, FakeUsageRepository())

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
        val viewModel = PreviewViewModel(repository, FakeUsageRepository())

        viewModel.analyze()
        advanceUntilIdle()

        assertEquals(error, viewModel.uiState.value.nothingFound)
        assertNull(viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.analyzing)
    }

    /** The "nothing found" ending says how many scans are left, because the server gave this one back. */
    @Test
    fun `new scan numbers reach the screen`() = runTest {
        val usage = FakeUsageRepository()
        val viewModel = PreviewViewModel(repository(), usage)
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.scanUsage)

        usage.refresh()
        advanceUntilIdle()

        assertEquals(UsageFixtures.free, viewModel.uiState.value.scanUsage)
    }

    @Test
    fun `nothing found keeps the scan numbers that are already loaded`() = runTest {
        val repository = repository()
        repository.analyzeResult = AppResult.Failure(DomainError.Api(422, "UNSUPPORTED_SCREENSHOT", "Nothing here."))
        val viewModel = PreviewViewModel(repository, FakeUsageRepository(UsageFixtures.free))

        viewModel.analyze()
        advanceUntilIdle()

        assertEquals(UsageFixtures.free, viewModel.uiState.value.scanUsage)
    }

    @Test
    fun `a reachable failure stays retryable`() = runTest {
        val repository = repository()
        repository.analyzeResult = AppResult.Failure(DomainError.Unreachable)
        val viewModel = PreviewViewModel(repository, FakeUsageRepository())

        viewModel.analyze()
        advanceUntilIdle()

        assertEquals(DomainError.Unreachable, viewModel.uiState.value.error)
        assertNull(viewModel.uiState.value.nothingFound)
    }

    /**
     * No scan is left this week. The host shows the limit sheet over Preview, and the button
     * stays "Analyze": Retry would get the same answer.
     */
    @Test
    fun `a reached scan limit sends the event and shows no Retry`() = runTest {
        val repository = repository()
        repository.analyzeResult = AppResult.Failure(
            DomainError.Api(429, "SCAN_LIMIT_REACHED", "You used all scans of this week."),
        )
        val viewModel = PreviewViewModel(repository, FakeUsageRepository())

        viewModel.events.test {
            viewModel.analyze()
            advanceUntilIdle()

            assertEquals(PreviewEvent.ScanLimitReached, awaitItem())
        }
        val state = viewModel.uiState.value
        // The screen writes "Retry" only when `error` is set.
        assertNull(state.error)
        assertNull(state.nothingFound)
        assertFalse(state.analyzing)
    }

    /** 125 seconds is long enough for an impatient second tap. It must not upload twice. */
    @Test
    fun `tapping analyze while it is already running does nothing`() = runTest {
        val repository = repository()
        val viewModel = PreviewViewModel(repository, FakeUsageRepository())

        viewModel.analyze()
        viewModel.analyze()
        advanceUntilIdle()

        assertEquals(1, repository.analyzeCalls)
    }

    @Test
    fun `retrying clears the message from the last attempt`() = runTest {
        val repository = repository()
        repository.analyzeResult = AppResult.Failure(DomainError.Unreachable)
        val viewModel = PreviewViewModel(repository, FakeUsageRepository())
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
        val viewModel = PreviewViewModel(repository, FakeUsageRepository())

        viewModel.events.test {
            viewModel.cancel()
            advanceUntilIdle()
            assertEquals(PreviewEvent.GoHome, awaitItem())
        }
        assertEquals(1, repository.rejectCalls)
    }

    // --- onboarding sample ----------------------------------------------------------------------

    private fun sampleRepository(kind: SampleKind) =
        FakeAnalysisFlowRepository(PersistedFlow(pendingScreenshot = screenshot, sample = kind))

    /** Preview shows the number of steps of the demo, and that depends on the sample. */
    @Test
    fun `a sample flow tells the screen which sample it is`() = runTest {
        val viewModel = PreviewViewModel(sampleRepository(SampleKind.Word), FakeUsageRepository())
        advanceUntilIdle()

        assertEquals(SampleKind.Word, viewModel.uiState.value.sample)
    }

    @Test
    fun `a screenshot of the user is not a sample`() = runTest {
        val viewModel = PreviewViewModel(repository(), FakeUsageRepository())
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.sample)
    }

    /**
     * The account saved this sample before, for example before a reinstall. There is no draft to
     * review, so the demo goes on to the share guide and not to the saved item.
     */
    @Test
    fun `a sample this account saved before ends the demo as saved`() = runTest {
        val repository = sampleRepository(SampleKind.Event)
        repository.analyzeResult = AppResult.Success(AnalyzeOutcome.ExistingItem(AnalysisKind.Calendar, "cal_1"))
        val viewModel = PreviewViewModel(repository, FakeUsageRepository())
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.analyze()
            // The real repository empties the flow before it answers.
            repository.flow.value = PersistedFlow()
            advanceUntilIdle()
            assertEquals(PreviewEvent.SampleAlreadySaved(AnalysisKind.Calendar), awaitItem())
        }
    }
}
