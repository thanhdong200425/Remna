package com.dong.remna.feature.draft.ui.calendar

import app.cash.turbine.test
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.common.FieldMessage
import com.dong.remna.core.domain.analysis.DraftAnalysis
import com.dong.remna.core.domain.analysis.PendingFinalization
import com.dong.remna.core.domain.analysis.PersistedFlow
import com.dong.remna.core.domain.analysis.SampleKind
import com.dong.remna.core.domain.calendar.CalendarDraft
import com.dong.remna.core.domain.calendar.CalendarField
import com.dong.remna.core.domain.calendar.ConfirmOutcome
import com.dong.remna.core.domain.vocabulary.VocabularyDraft
import com.dong.remna.core.testing.FakeAnalysisFlowRepository
import com.dong.remna.core.testing.FakeAndroidCalendars
import com.dong.remna.core.testing.FakeSelectedCalendarStore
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

/**
 * The draft screen's state, with the flow, the device's calendars and the remembered choice all
 * faked — except the selected-calendar store, which is real over a temporary file, because what it
 * is for is surviving a write.
 */
class DraftViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val calendars = FakeAndroidCalendars()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    // --- what arrives on screen -----------------------------------------------------------------

    @Test
    fun `the stored draft and its calendars reach the screen`() = runTest {
        val viewModel = viewModel(flowWithDraft())
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("Team planning", state.draft?.title)
        assertEquals(listOf("Personal", "Work"), state.calendars.map { it.title })
        assertEquals(CalendarPermissionState.Granted, state.permission)
    }

    /** The primary calendar is first in the list, and nothing is said about a fallback on a first run. */
    @Test
    fun `the primary calendar is selected when nothing has been chosen before`() = runTest {
        val viewModel = viewModel(flowWithDraft())
        advanceUntilIdle()

        assertEquals("1", viewModel.uiState.value.selectedCalendarId)
        assertNull(viewModel.uiState.value.fallbackCalendarTitle)
    }

    @Test
    fun `the calendar chosen last time is selected again`() = runTest {
        val viewModel = viewModel(flowWithDraft(), selectedCalendar = FakeSelectedCalendarStore("2"))
        advanceUntilIdle()

        assertEquals("2", viewModel.uiState.value.selectedCalendarId)
        assertNull(viewModel.uiState.value.fallbackCalendarTitle)
    }

    /** A remembered calendar that is no longer on the phone falls back, and says which one it used. */
    @Test
    fun `a calendar that has gone missing falls back to the primary and names it`() = runTest {
        val viewModel = viewModel(flowWithDraft(), selectedCalendar = FakeSelectedCalendarStore("gone"))
        advanceUntilIdle()

        assertEquals("1", viewModel.uiState.value.selectedCalendarId)
        assertEquals("Personal", viewModel.uiState.value.fallbackCalendarTitle)
    }

    @Test
    fun `a phone with no writable calendar says so`() = runTest {
        calendars.writableResult = AppResult.Failure(DomainError.NoWritableCalendar)
        val viewModel = viewModel(flowWithDraft())
        advanceUntilIdle()

        assertEquals(DomainError.NoWritableCalendar, viewModel.uiState.value.error)
        assertTrue(viewModel.uiState.value.calendars.isEmpty())
    }

    // --- editing --------------------------------------------------------------------------------

    /** Every edit is written through, or Back and Resume would return the model's text, not the user's. */
    @Test
    fun `an edit is persisted immediately`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWithDraft())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onDraftChange(draft.copy(title = "Sprint review"))
        advanceUntilIdle()

        assertEquals("Sprint review", repository.persistedDrafts.last().title)
    }

    @Test
    fun `validation runs on every edit`() = runTest {
        val viewModel = viewModel(flowWithDraft())
        advanceUntilIdle()

        viewModel.onDraftChange(draft.copy(title = "   "))
        advanceUntilIdle()

        assertEquals(FieldMessage.Key.TitleRequired, viewModel.uiState.value.errors[CalendarField.Title])
    }

    /**
     * Moving the start drags the end with it. End date and time live behind the disclosure, so a
     * start pushed past them would otherwise fail validation somewhere the user cannot see.
     */
    @Test
    fun `moving the start shifts the end by the same length`() = runTest {
        val viewModel = viewModel(flowWithDraft())
        advanceUntilIdle()

        viewModel.onStartChange("2026-09-03", "14:00")
        advanceUntilIdle()

        val moved = viewModel.uiState.value.draft
        assertEquals("2026-09-03", moved?.endDate)
        assertEquals("15:00", moved?.endTime)
    }

    @Test
    fun `moving the start rolls the end over midnight`() = runTest {
        val viewModel = viewModel(flowWithDraft())
        advanceUntilIdle()

        viewModel.onStartChange("2026-09-03", "23:30")
        advanceUntilIdle()

        val moved = viewModel.uiState.value.draft
        assertEquals("2026-09-04", moved?.endDate)
        assertEquals("00:30", moved?.endTime)
    }

    /** A draft whose end is missing has no length worth preserving, so nothing is invented for it. */
    @Test
    fun `moving the start invents no end when there was none`() = runTest {
        val viewModel = viewModel(flowWithDraft(draft.copy(endDate = null, endTime = null)))
        advanceUntilIdle()

        viewModel.onStartChange("2026-09-03", "14:00")
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.draft?.endDate)
        assertNull(viewModel.uiState.value.draft?.endTime)
    }

    /** Editing the end never drags the start — the shift is one-directional. */
    @Test
    fun `editing the end leaves the start alone`() = runTest {
        val viewModel = viewModel(flowWithDraft())
        advanceUntilIdle()

        viewModel.onDraftChange(draft.copy(endTime = "12:00"))
        advanceUntilIdle()

        assertEquals("09:30", viewModel.uiState.value.draft?.startTime)
    }

    @Test
    fun `choosing a timezone closes the sheet and keeps it on the draft`() = runTest {
        val viewModel = viewModel(flowWithDraft())
        advanceUntilIdle()

        viewModel.onTimeZoneSheetOpen()
        assertTrue(viewModel.uiState.value.showTimeZoneSheet)

        viewModel.onTimeZoneChosen("America/New_York")
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.showTimeZoneSheet)
        assertEquals("America/New_York", viewModel.uiState.value.draft?.timeZone)
    }

    // --- confirming -----------------------------------------------------------------------------

    @Test
    fun `confirming sends the edited draft and the chosen calendar`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWithDraft())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onCalendarChosen("2")
        viewModel.onDraftChange(draft.copy(title = "Sprint review"))
        advanceUntilIdle()
        viewModel.onConfirm()
        advanceUntilIdle()

        val (calendarId, sent) = repository.confirmedCalendars.single()
        assertEquals("2", calendarId)
        assertEquals("Sprint review", sent.title)
    }

    @Test
    fun `a successful confirm leaves for Home and names the calendar`() = runTest {
        val viewModel = viewModel(flowWithDraft())
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onConfirm()
            advanceUntilIdle()
            assertEquals(DraftEvent.Saved("item-1", "Personal"), awaitItem())
        }
    }

    @Test
    fun `the chosen calendar is remembered for next time`() = runTest {
        val store = FakeSelectedCalendarStore()
        val viewModel = viewModel(flowWithDraft(), selectedCalendar = store)
        advanceUntilIdle()

        viewModel.onCalendarChosen("2")
        viewModel.onConfirm()
        advanceUntilIdle()

        assertEquals(listOf("2"), store.written)
    }

    /**
     * The button is never disabled by validation, so tapping it with errors showing is how the user
     * finds out which field is wrong. Nothing is sent.
     */
    @Test
    fun `confirming an invalid draft explains instead of saving`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWithDraft(draft.copy(title = null)))
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onConfirm()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.showInvalidNotice)
        assertTrue(repository.confirmedCalendars.isEmpty())
    }

    /** An error hidden behind the disclosure has to open it, or the user is told to fix the invisible. */
    @Test
    fun `an error in a collapsed field opens the disclosure`() = runTest {
        val viewModel = viewModel(flowWithDraft(draft.copy(endTime = null)))
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.showMore)
        viewModel.onConfirm()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.showMore)
    }

    @Test
    fun `the server's field errors reach the screen`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWithDraft())
        repository.confirmCalendarResult = AppResult.Failure(
            DomainError.Api(
                status = 422,
                code = "INVALID_CALENDAR_DRAFT",
                message = "Review the highlighted calendar fields.",
                fieldErrors = mapOf("startDate" to "Start date is required."),
            ),
        )
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onConfirm()
        advanceUntilIdle()

        val error = viewModel.uiState.value.error as DomainError.Api
        assertEquals(mapOf("startDate" to "Start date is required."), error.fieldErrors)
        assertFalse(viewModel.uiState.value.saving)
    }

    /** A retriable failure keeps the user here, with the draft intact and the button live again. */
    @Test
    fun `a failed confirm stays on the screen`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWithDraft())
        repository.confirmCalendarResult = AppResult.Failure(DomainError.Unreachable)
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onConfirm()
        advanceUntilIdle()

        assertEquals(DomainError.Unreachable, viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.saving)
        assertEquals("Team planning", viewModel.uiState.value.draft?.title)
    }

    /**
     * The one failure that cannot be retried: the flow is already gone, so staying here would leave
     * the user on a screen with nothing behind it.
     */
    @Test
    fun `an expired draft with an event leaves for Home`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWithDraft())
        repository.confirmCalendarResult = AppResult.Failure(DomainError.DraftExpiredWithEvent)
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onConfirm()
            advanceUntilIdle()
            assertEquals(DraftEvent.ExpiredWithEvent(eventRemoved = true), awaitItem())
        }
    }

    /** Home has to say something different when the event is still in the calendar. */
    @Test
    fun `an expired draft whose event could not be deleted says so`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWithDraft())
        repository.confirmCalendarResult = AppResult.Failure(DomainError.DraftExpiredEventLeft)
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onConfirm()
            advanceUntilIdle()
            assertEquals(DraftEvent.ExpiredWithEvent(eventRemoved = false), awaitItem())
        }
    }

    @Test
    fun `an analysis saved elsewhere leaves for Home`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWithDraft())
        repository.confirmCalendarResult = AppResult.Success(ConfirmOutcome.AlreadySaved("item-42"))
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onConfirm()
            advanceUntilIdle()
            assertEquals(DraftEvent.AlreadySaved, awaitItem())
        }
    }

    // --- resuming and discarding ------------------------------------------------------------------

    /** A flow with an event already on the device retries rather than creating a second one. */
    @Test
    fun `a resumed flow shows the retry label and its notice`() = runTest {
        val viewModel = viewModel(resumedFlow())
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isRetry)
        assertTrue(viewModel.uiState.value.hasPendingFinalization)
        assertTrue(viewModel.uiState.value.isLocked)
    }

    /**
     * The event exists, and the server finalizes the draft it reserved, so an edit could not reach
     * either of them. The screen disables its fields; this checks the rule where the state lives.
     */
    @Test
    fun `a resumed flow ignores every edit`() = runTest {
        val repository = FakeAnalysisFlowRepository(resumedFlow())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onDraftChange(draft.copy(title = "Changed"))
        viewModel.onStartChange("2026-09-03", "11:00")
        viewModel.onTimeZoneChosen("Europe/Paris")
        viewModel.onCalendarChosen("2")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("Team planning", state.draft?.title)
        assertEquals("2026-09-02", state.draft?.startDate)
        assertEquals("Asia/Ho_Chi_Minh", state.draft?.timeZone)
        assertEquals("1", state.selectedCalendarId)
        assertTrue(repository.persistedDrafts.isEmpty())
    }

    /** A locked form cannot be fixed, so a stale validation error must not block the retry. */
    @Test
    fun `a resumed flow retries even when the stored draft is invalid`() = runTest {
        val invalid = flowWithDraft(draft.copy(title = "")).copy(
            pendingFinalization = PendingFinalization(
                analysisId = "an_1",
                androidCalendarId = "1",
                androidEventId = "event-77",
            ),
        )
        val repository = FakeAnalysisFlowRepository(invalid)
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onConfirm()
        advanceUntilIdle()

        assertEquals(1, repository.confirmedCalendars.size)
        assertFalse(viewModel.uiState.value.showInvalidNotice)
    }

    /** The event is in the calendar the first attempt used, so a retry must not remember another. */
    @Test
    fun `a retry does not change the remembered calendar`() = runTest {
        val store = FakeSelectedCalendarStore("1")
        val viewModel = viewModel(resumedFlow(), selectedCalendar = store)
        advanceUntilIdle()

        viewModel.onConfirm()
        advanceUntilIdle()

        assertTrue(store.written.isEmpty())
    }

    @Test
    fun `discarding asks first`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWithDraft())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onDiscardRequest()

        assertTrue(viewModel.uiState.value.showDiscardDialog)
        assertEquals(0, repository.rejectCalls)
    }

    @Test
    fun `keeping the draft discards nothing`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWithDraft())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onDiscardRequest()
        viewModel.onDiscardDismiss()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.showDiscardDialog)
        assertEquals(0, repository.rejectCalls)
    }

    @Test
    fun `confirming the discard throws the draft away and leaves`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWithDraft())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onDiscardConfirm()
            advanceUntilIdle()
            assertEquals(DraftEvent.Left, awaitItem())
        }
        assertEquals(1, repository.rejectCalls)
    }

    // --- onboarding sample ------------------------------------------------------------------------

    @Test
    fun `a sample flow says so on screen`() = runTest {
        val viewModel = viewModel(flowWithDraft().copy(sample = SampleKind.Event))
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isSample)
    }

    @Test
    fun `saving a sample ends the sample instead of opening the item`() = runTest {
        val viewModel = viewModel(flowWithDraft().copy(sample = SampleKind.Event))
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onConfirm()
            advanceUntilIdle()
            assertEquals(DraftEvent.SampleFinished(saved = true), awaitItem())
        }
    }

    @Test
    fun `a sample is discarded without the dialog`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWithDraft().copy(sample = SampleKind.Event))
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onDiscardRequest()
            advanceUntilIdle()
            assertEquals(DraftEvent.SampleFinished(saved = false), awaitItem())
        }
        assertFalse(viewModel.uiState.value.showDiscardDialog)
        assertEquals(1, repository.rejectCalls)
    }

    /** The dialog is the only place that says discarding deletes the event already in the calendar. */
    @Test
    fun `a sample with an event in the calendar still asks before discarding`() = runTest {
        val repository = FakeAnalysisFlowRepository(resumedFlow().copy(sample = SampleKind.Event))
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onDiscardRequest()

        assertTrue(viewModel.uiState.value.showDiscardDialog)
        assertEquals(0, repository.rejectCalls)
    }

    /** Skip in the demo header ends at Home. The share guide is only for a demo the user finished. */
    @Test
    fun `skipping the demo discards the sample and leaves, without the share guide`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWithDraft().copy(sample = SampleKind.Event))
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onSkipDemo()
            advanceUntilIdle()
            assertEquals(DraftEvent.Left, awaitItem())
        }
        assertFalse(viewModel.uiState.value.showDiscardDialog)
        assertEquals(1, repository.rejectCalls)
    }

    @Test
    fun `skipping the demo asks first when the sample has an event in the calendar`() = runTest {
        val repository = FakeAnalysisFlowRepository(resumedFlow().copy(sample = SampleKind.Event))
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onSkipDemo()
        assertTrue(viewModel.uiState.value.showDiscardDialog)
        assertEquals(0, repository.rejectCalls)

        viewModel.events.test {
            viewModel.onDiscardConfirm()
            advanceUntilIdle()
            assertEquals(DraftEvent.Left, awaitItem())
        }
        assertEquals(1, repository.rejectCalls)
    }

    /** Skip, then "Keep my draft", then Discard: the last choice decides where the demo ends. */
    @Test
    fun `a discard after a cancelled skip still goes on to the share guide`() = runTest {
        val repository = FakeAnalysisFlowRepository(resumedFlow().copy(sample = SampleKind.Event))
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onSkipDemo()
        viewModel.onDiscardDismiss()
        viewModel.onDiscardRequest()

        viewModel.events.test {
            viewModel.onDiscardConfirm()
            advanceUntilIdle()
            assertEquals(DraftEvent.SampleFinished(saved = false), awaitItem())
        }
    }

    /** The first save reached the server and only its answer was lost. The demo still goes on. */
    @Test
    fun `a sample that was already saved ends the sample as saved`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWithDraft().copy(sample = SampleKind.Event))
        repository.confirmCalendarResult = AppResult.Success(ConfirmOutcome.AlreadySaved("item-1"))
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onConfirm()
            advanceUntilIdle()
            assertEquals(DraftEvent.SampleFinished(saved = true), awaitItem())
        }
    }

    // --- the entry guard --------------------------------------------------------------------------

    @Test
    fun `a flow with no analysis sends the user Home`() = runTest {
        val viewModel = viewModel(PersistedFlow())

        viewModel.events.test {
            advanceUntilIdle()
            assertEquals(DraftEvent.Left, awaitItem())
        }
    }

    @Test
    fun `a vocabulary analysis goes to word choice first`() = runTest {
        val vocabulary = PersistedFlow(
            analysis = DraftAnalysis.Vocabulary(
                analysisId = "an_1",
                expiresAt = "2026-09-10T00:00:00.000Z",
                draft = VocabularyDraft(),
            ),
        )
        val viewModel = viewModel(vocabulary)

        viewModel.events.test {
            advanceUntilIdle()
            assertEquals(DraftEvent.OpenChooseWord, awaitItem())
        }
    }

    /**
     * A successful confirm empties the flow, which the entry guard would otherwise read as "nothing
     * to show here" and answer with a second navigation. Expo avoids the same race by checking the
     * current pathname.
     */
    @Test
    fun `emptying the flow after a save does not navigate twice`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWithDraft())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onConfirm()
            advanceUntilIdle()
            assertEquals(DraftEvent.Saved("item-1", "Personal"), awaitItem())

            repository.flow.value = PersistedFlow()
            advanceUntilIdle()
            expectNoEvents()
        }
    }

    // --- permission -------------------------------------------------------------------------------

    @Test
    fun `a refused permission that can be asked again offers a retry`() = runTest {
        calendars.denyPermission()
        val viewModel = viewModel(flowWithDraft())
        advanceUntilIdle()

        viewModel.onPermissionResult(granted = false, canAskAgain = true)

        assertEquals(CalendarPermissionState.Denied, viewModel.uiState.value.permission)
    }

    /** Android stops showing the dialog after the second refusal, so this state needs Settings, not a retry. */
    @Test
    fun `a permanently refused permission is a different state`() = runTest {
        calendars.denyPermission()
        val viewModel = viewModel(flowWithDraft())
        advanceUntilIdle()

        viewModel.onPermissionResult(granted = false, canAskAgain = false)

        assertEquals(CalendarPermissionState.Blocked, viewModel.uiState.value.permission)
    }

    @Test
    fun `granting the permission loads the calendars`() = runTest {
        calendars.permissionGranted = false
        val viewModel = viewModel(flowWithDraft())
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.calendars.isEmpty())

        calendars.permissionGranted = true
        viewModel.onPermissionResult(granted = true, canAskAgain = false)
        advanceUntilIdle()

        assertEquals(listOf("Personal", "Work"), viewModel.uiState.value.calendars.map { it.title })
    }

    /** Coming back from Settings with the permission granted has to pick it up without another prompt. */
    @Test
    fun `returning with the permission granted loads the calendars`() = runTest {
        calendars.permissionGranted = false
        val viewModel = viewModel(flowWithDraft())
        advanceUntilIdle()

        calendars.permissionGranted = true
        viewModel.onResumed()
        advanceUntilIdle()

        assertEquals(CalendarPermissionState.Granted, viewModel.uiState.value.permission)
        assertEquals("1", viewModel.uiState.value.selectedCalendarId)
    }

    @Test
    fun `confirming is blocked while the permission is missing`() = runTest {
        calendars.denyPermission()
        val viewModel = viewModel(flowWithDraft())
        advanceUntilIdle()
        viewModel.onPermissionResult(granted = false, canAskAgain = true)

        assertFalse(viewModel.uiState.value.canConfirm)
    }

    /**
     * The switch screen replaces this one, and then the flow changes kind. Without the latch this
     * screen would answer that change with a navigation of its own, on top of the switch screen's.
     */
    @Test
    fun `nothing navigates from here once a kind switch has started`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWithDraft())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onSwitchKindStarted()
            repository.flow.value = PersistedFlow(
                analysis = DraftAnalysis.Vocabulary(
                    analysisId = "an_1",
                    expiresAt = "2026-09-10T00:00:00.000Z",
                    draft = VocabularyDraft(),
                ),
            )
            advanceUntilIdle()
            repository.flow.value = PersistedFlow()
            advanceUntilIdle()

            expectNoEvents()
        }
    }

    // --- helpers ----------------------------------------------------------------------------------

    private fun viewModel(
        flow: PersistedFlow = flowWithDraft(),
        repository: FakeAnalysisFlowRepository = FakeAnalysisFlowRepository(flow),
        selectedCalendar: FakeSelectedCalendarStore = FakeSelectedCalendarStore(),
    ) = DraftViewModel(
        repository = repository,
        calendars = calendars,
        selectedCalendar = selectedCalendar,
    )

    private fun flowWithDraft(value: CalendarDraft = draft) = PersistedFlow(
        analysis = DraftAnalysis.Calendar(
            analysisId = "an_1",
            expiresAt = "2026-09-10T00:00:00.000Z",
            draft = value,
        ),
    )

    private fun resumedFlow() = flowWithDraft().copy(
        pendingFinalization = PendingFinalization(
            analysisId = "an_1",
            androidCalendarId = "1",
            androidEventId = "event-77",
        ),
    )

    private companion object {
        /** One hour, in a zone with no daylight saving, so a shift is exactly what it looks like. */
        val draft = CalendarDraft(
            title = "Team planning",
            startDate = "2026-09-02",
            startTime = "09:30",
            endDate = "2026-09-02",
            endTime = "10:30",
            timeZone = "Asia/Ho_Chi_Minh",
        )
    }
}
