package com.dong.remna.feature.draft.ui.switchkind

import app.cash.turbine.test
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.analysis.DraftAnalysis
import com.dong.remna.core.domain.analysis.PendingScreenshot
import com.dong.remna.core.domain.analysis.PersistedFlow
import com.dong.remna.core.domain.analysis.ScreenshotMimeType
import com.dong.remna.core.domain.calendar.CalendarDraft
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

class SwitchKindViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    // --- how a switch ends -----------------------------------------------------------------------

    @Test
    fun `the pending switch is sent as the screen opens, and its draft is opened`() = runTest {
        val repository = FakeAnalysisFlowRepository(pendingFlow())
        repository.switchKindResult = AppResult.Success(vocabulary)
        val viewModel = SwitchKindViewModel(repository)

        viewModel.events.test {
            advanceUntilIdle()

            assertEquals(SwitchKindEvent.Switched(AnalysisKind.Vocabulary), awaitItem())
        }
        assertEquals(1, repository.switchKindCalls)
    }

    @Test
    fun `the screen shows which kind it is looking for, over the screenshot`() = runTest {
        val repository = FakeAnalysisFlowRepository(pendingFlow())
        repository.switchKindResult = AppResult.Failure(DomainError.Network)
        val viewModel = SwitchKindViewModel(repository)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(AnalysisKind.Vocabulary, state.target)
        assertEquals(SCREENSHOT_URI, state.screenshotUri)
    }

    /** The server did not switch, so the way back is the draft the user came from. */
    @Test
    fun `nothing found goes back to the kind the draft was on`() = runTest {
        val repository = FakeAnalysisFlowRepository(pendingFlow())
        repository.switchKindResult = AppResult.Failure(apiError(422, "KIND_NOT_FOUND"))
        val viewModel = SwitchKindViewModel(repository)

        viewModel.events.test {
            advanceUntilIdle()

            assertEquals(
                SwitchKindEvent.NothingFound(asked = AnalysisKind.Vocabulary, backTo = AnalysisKind.Calendar),
                awaitItem(),
            )
        }
    }

    /**
     * No scan is left this week. The server did not switch, so the way back is the draft the user
     * came from, and the host shows the limit sheet over it.
     */
    @Test
    fun `a reached scan limit goes back to the draft and shows no Retry`() = runTest {
        val repository = FakeAnalysisFlowRepository(pendingFlow())
        repository.switchKindResult = AppResult.Failure(apiError(429, "SCAN_LIMIT_REACHED"))
        val viewModel = SwitchKindViewModel(repository)

        viewModel.events.test {
            advanceUntilIdle()

            assertEquals(SwitchKindEvent.ScanLimitReached(backTo = AnalysisKind.Calendar), awaitItem())
        }
        // The screen draws Retry and Discard only when `error` is set.
        assertNull(viewModel.uiState.value.error)
        assertEquals(1, repository.switchKindCalls)
    }

    @Test
    fun `a draft that is gone on the server ends the flow with a message`() = runTest {
        val repository = FakeAnalysisFlowRepository(pendingFlow())
        repository.switchKindResult = AppResult.Failure(apiError(404, "ANALYSIS_NOT_FOUND"))
        val viewModel = SwitchKindViewModel(repository)

        viewModel.events.test {
            advanceUntilIdle()

            assertEquals(SwitchKindEvent.Expired, awaitItem())
        }
    }

    // --- a failure with no clear answer ----------------------------------------------------------

    @Test
    fun `a failure stays on the screen with its message`() = runTest {
        val repository = FakeAnalysisFlowRepository(pendingFlow())
        repository.switchKindResult = AppResult.Failure(DomainError.Network)
        val viewModel = SwitchKindViewModel(repository)

        viewModel.events.test {
            advanceUntilIdle()
            expectNoEvents()
        }
        val state = viewModel.uiState.value
        assertFalse(state.switching)
        assertEquals(DomainError.Network, state.error)
    }

    @Test
    fun `Retry sends the same switch again`() = runTest {
        val repository = FakeAnalysisFlowRepository(pendingFlow())
        repository.switchKindResult = AppResult.Failure(DomainError.Network)
        val viewModel = SwitchKindViewModel(repository)
        advanceUntilIdle()

        repository.switchKindResult = AppResult.Success(vocabulary)
        viewModel.events.test {
            viewModel.onRetry()
            advanceUntilIdle()

            assertEquals(SwitchKindEvent.Switched(AnalysisKind.Vocabulary), awaitItem())
        }
        assertEquals(2, repository.switchKindCalls)
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun `Discard asks first, and then throws the flow away`() = runTest {
        val repository = FakeAnalysisFlowRepository(pendingFlow())
        repository.switchKindResult = AppResult.Failure(DomainError.Network)
        val viewModel = SwitchKindViewModel(repository)
        advanceUntilIdle()

        viewModel.onDiscardRequest()
        assertTrue(viewModel.uiState.value.showDiscardDialog)
        assertEquals(0, repository.rejectCalls)

        viewModel.onDiscardDismiss()
        assertFalse(viewModel.uiState.value.showDiscardDialog)

        viewModel.events.test {
            viewModel.onDiscardRequest()
            viewModel.onDiscardConfirm()
            advanceUntilIdle()

            assertEquals(SwitchKindEvent.Left, awaitItem())
        }
        assertEquals(1, repository.rejectCalls)
    }

    // --- opened with nothing to do ---------------------------------------------------------------

    @Test
    fun `no draft at all leaves quietly`() = runTest {
        val repository = FakeAnalysisFlowRepository(PersistedFlow())
        val viewModel = SwitchKindViewModel(repository)

        viewModel.events.test {
            advanceUntilIdle()

            assertEquals(SwitchKindEvent.Left, awaitItem())
        }
        assertEquals(0, repository.switchKindCalls)
    }

    @Test
    fun `a draft with no switch pending opens as it is, with no request`() = runTest {
        val repository = FakeAnalysisFlowRepository(PersistedFlow(analysis = calendar))
        val viewModel = SwitchKindViewModel(repository)

        viewModel.events.test {
            advanceUntilIdle()

            assertEquals(SwitchKindEvent.Switched(AnalysisKind.Calendar), awaitItem())
        }
        assertEquals(0, repository.switchKindCalls)
    }

    // --- helpers ---------------------------------------------------------------------------------

    private fun pendingFlow() = PersistedFlow(
        pendingScreenshot = PendingScreenshot(
            uri = SCREENSHOT_URI,
            name = "a.png",
            mimeType = ScreenshotMimeType.Png,
            idempotencyKey = "550e8400-e29b-41d4-a716-446655440000",
        ),
        analysis = calendar,
        pendingKindSwitch = AnalysisKind.Vocabulary,
    )

    private fun apiError(status: Int, code: String) = DomainError.Api(status = status, code = code, message = code)

    private companion object {
        const val SCREENSHOT_URI = "file:///cache/screenshots/a.png"
        const val EXPIRES_AT = "2026-09-10T00:00:00.000Z"

        val calendar = DraftAnalysis.Calendar(
            analysisId = "an_1",
            expiresAt = EXPIRES_AT,
            draft = CalendarDraft(title = "Team planning", timeZone = "UTC"),
        )

        val vocabulary = DraftAnalysis.Vocabulary(
            analysisId = "an_1",
            expiresAt = EXPIRES_AT,
            alternativeKinds = listOf(AnalysisKind.Calendar),
            draft = VocabularyDraft(sourceSentence = "The deal fell through."),
        )
    }
}
