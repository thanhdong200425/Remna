package com.dong.remna.feature.intake.ui

import app.cash.turbine.test
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.analysis.DraftAnalysis
import com.dong.remna.core.domain.analysis.PendingFinalization
import com.dong.remna.core.domain.analysis.PendingScreenshot
import com.dong.remna.core.domain.analysis.PersistedFlow
import com.dong.remna.core.domain.analysis.SampleKind
import com.dong.remna.core.domain.analysis.ScreenshotMimeType
import com.dong.remna.core.domain.analysis.ScreenshotSource
import com.dong.remna.core.domain.analytics.AnalyticsEvent
import com.dong.remna.core.domain.analytics.AnalyticsTracker
import com.dong.remna.core.domain.calendar.CalendarDraft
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The confirmation rule, which is the one piece of behaviour in this app that has no Expo original
 * to compare against: the provider there discards an in-flight draft silently.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class IntakeViewModelTest {

    @Test
    fun `intake records each source without retaining its private uri`() = runTest {
        val events = mutableListOf<AnalyticsEvent>()
        val repository = FakeAnalysisFlowRepository()
        val viewModel = IntakeViewModel(repository, AnalyticsTracker { events.add(it) })
        viewModel.onScreenshotChosen(ScreenshotSource("content://private/picked.png"))
        advanceUntilIdle()
        viewModel.onScreenshotShared(ScreenshotSource("content://private/shared.png"))
        advanceUntilIdle()
        viewModel.onScreenshotChosen(
            ScreenshotSource("file:///private/sample.png", sample = SampleKind.entries.first()),
        )
        advanceUntilIdle()
        assertEquals(listOf("picker", "share", "sample"), events.map { it.parameters["source"] })
        assertTrue(events.all { it.name == "screenshot_selected" && it.parameters.keys == setOf("source") })
    }

    @Test
    fun `confirming replacement does not log a second selection`() = runTest {
        val events = mutableListOf<AnalyticsEvent>()
        val repository = FakeAnalysisFlowRepository(PersistedFlow(pendingScreenshot = screenshot, analysis = analysis))
        val viewModel = IntakeViewModel(repository, AnalyticsTracker { events.add(it) })
        viewModel.onScreenshotShared(ScreenshotSource("content://private/shared.png"))
        advanceUntilIdle()
        viewModel.confirmReplace()
        advanceUntilIdle()
        assertEquals(listOf("screenshot_selected"), events.map { it.name })
    }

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

    private val analysis = DraftAnalysis.Calendar(
        analysisId = "an_1",
        expiresAt = "2026-09-10T00:00:00.000Z",
        draft = CalendarDraft(title = "Team planning", timeZone = "UTC"),
    )

    @Test
    fun `an empty flow stages straight away and opens Preview`() = runTest {
        val repository = FakeAnalysisFlowRepository()
        val viewModel = IntakeViewModel(repository)

        viewModel.events.test {
            viewModel.onScreenshotChosen(ScreenshotSource("content://media/1"))
            advanceUntilIdle()

            assertEquals(IntakeEvent.OpenPreview, awaitItem())
            assertEquals(1, repository.staged.size)
            assertNull(viewModel.uiState.value.replaceRequest)
        }
    }

    /**
     * A staged screenshot with no analysis is not work in progress. The user picked it, they are
     * looking at it, and picking another one is how they change their mind — a dialog there would
     * be a question about nothing.
     */
    @Test
    fun `replacing a screenshot that was never analyzed asks nothing`() = runTest {
        val repository = FakeAnalysisFlowRepository(PersistedFlow(pendingScreenshot = screenshot))
        val viewModel = IntakeViewModel(repository)

        viewModel.onScreenshotChosen(ScreenshotSource("content://media/2"))
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.replaceRequest)
        assertEquals(1, repository.staged.size)
    }

    @Test
    fun `replacing a screenshot with a draft behind it asks first and stages nothing yet`() = runTest {
        val repository = FakeAnalysisFlowRepository(
            PersistedFlow(pendingScreenshot = screenshot, analysis = analysis),
        )
        val viewModel = IntakeViewModel(repository)

        viewModel.onScreenshotChosen(ScreenshotSource("content://media/2"))
        advanceUntilIdle()

        val request = viewModel.uiState.value.replaceRequest
        assertEquals(ScreenshotSource("content://media/2"), request?.source)
        assertFalse(request!!.wouldDeleteCalendarEvent)
        assertTrue(repository.staged.isEmpty())
    }

    /** The wording changes here, because by now a real event exists in the user's calendar. */
    @Test
    fun `a pending calendar event is flagged so the dialog can say so`() = runTest {
        val repository = FakeAnalysisFlowRepository(
            PersistedFlow(
                pendingScreenshot = screenshot,
                analysis = analysis,
                pendingFinalization = PendingFinalization("an_1", "cal-1", "event-1"),
            ),
        )
        val viewModel = IntakeViewModel(repository)

        viewModel.onScreenshotChosen(ScreenshotSource("content://media/2"))
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.replaceRequest!!.wouldDeleteCalendarEvent)
    }

    @Test
    fun `confirming the dialog stages the screenshot that was held`() = runTest {
        val repository = FakeAnalysisFlowRepository(
            PersistedFlow(pendingScreenshot = screenshot, analysis = analysis),
        )
        val viewModel = IntakeViewModel(repository)

        viewModel.events.test {
            viewModel.onScreenshotChosen(ScreenshotSource("content://media/2"))
            advanceUntilIdle()
            viewModel.confirmReplace()
            advanceUntilIdle()

            assertEquals(IntakeEvent.OpenPreview, awaitItem())
            assertEquals(listOf(ScreenshotSource("content://media/2")), repository.staged)
            assertNull(viewModel.uiState.value.replaceRequest)
        }
    }

    @Test
    fun `dismissing the dialog keeps the draft and stages nothing`() = runTest {
        val repository = FakeAnalysisFlowRepository(
            PersistedFlow(pendingScreenshot = screenshot, analysis = analysis),
        )
        val viewModel = IntakeViewModel(repository)

        viewModel.onScreenshotChosen(ScreenshotSource("content://media/2"))
        advanceUntilIdle()
        viewModel.dismissReplace()

        assertNull(viewModel.uiState.value.replaceRequest)
        assertTrue(repository.staged.isEmpty())
    }

    @Test
    fun `an unreadable file surfaces its own message and opens nothing`() = runTest {
        val repository = FakeAnalysisFlowRepository()
        repository.setPendingScreenshotResult = AppResult.Failure(DomainError.UnsupportedScreenshotType)
        val viewModel = IntakeViewModel(repository)

        viewModel.events.test {
            viewModel.onScreenshotChosen(ScreenshotSource("content://media/3", "image/gif"))
            advanceUntilIdle()

            expectNoEvents()
            assertEquals(DomainError.UnsupportedScreenshotType, viewModel.uiState.value.error)
            assertFalse(viewModel.uiState.value.staging)
        }
    }
}
