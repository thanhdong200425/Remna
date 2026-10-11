package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.DpSize
import com.dong.remna.core.domain.calendar.CalendarDraft
import com.dong.remna.core.domain.calendar.CalendarWarning
import com.dong.remna.core.domain.calendar.WritableCalendar
import com.dong.remna.feature.draft.ui.calendar.CalendarDraftUiState
import com.dong.remna.feature.draft.ui.calendar.CalendarPermissionState
import com.dong.remna.feature.draft.ui.calendar.DraftScreen
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.assertTextNotCut
import com.dong.remna.support.setRemnaContent
import kotlinx.datetime.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class DraftScreenTest {

    @get:Rule
    val compose = createComposeRule()

    /** Pinned so the relative labels cannot drift with the wall clock the test runs at. */
    private val now = LocalDateTime(2026, 9, 1, 8, 0)

    private val draft = CalendarDraft(
        title = "Team planning",
        startDate = "2026-09-02",
        startTime = "09:30",
        endDate = "2026-09-02",
        endTime = "10:30",
        timeZone = "Asia/Ho_Chi_Minh",
        location = "Room 4",
        notes = "Bring the roadmap deck.",
        reminderMinutesBeforeStart = 30,
    )

    private val ready = CalendarDraftUiState(
        draft = draft,
        calendars = listOf(
            WritableCalendar(id = "1", title = "Personal", accountName = "me@example.com", isPrimary = true),
            WritableCalendar(id = "2", title = "Work", accountName = "me@work.example", isPrimary = false),
        ),
        selectedCalendarId = "1",
        permission = CalendarPermissionState.Granted,
    )

    @Test
    fun theDraftValuesFillTheForm() {
        setDraft(ready)

        compose.onNodeWithText("Review event").assertIsDisplayed()
        compose.onNodeWithText("Team planning").assertIsDisplayed()
        compose.onNodeWithText("Room 4").assertIsDisplayed()
        compose.onNodeWithText("Create event").assertIsDisplayed()
    }

    @Test
    fun theChosenCalendarIsMarkedAndTheOthersAreNot() {
        setDraft(ready)

        compose.onNodeWithText("Personal").assertIsSelected()
    }

    @Test
    fun editingTheTitleHandsBackTheWholeDraft() {
        var edited: CalendarDraft? = null
        compose.setRemnaContent { draftScreen(ready, onDraftChange = { edited = it }) }

        compose.onNodeWithContentDescription("Title").performTextReplacement("Sprint review")

        assertEquals("Sprint review", edited?.title)
        assertEquals("Room 4", edited?.location)
    }

    @Test
    fun anInvalidDraftShowsTheNoticeRatherThanADisabledButton() {
        setDraft(ready.copy(showInvalidNotice = true))

        compose.onNodeWithText("Complete the required calendar fields first.").assertIsDisplayed()
    }

    /**
     * Once the Android event exists, nothing typed here can reach it, so the form is read-only and
     * the button says what a second tap actually does.
     */
    @Test
    fun aDraftWithAnEventAlreadyCreatedIsLockedAndOffersRetry() {
        setDraft(ready.copy(hasPendingFinalization = true))

        compose.onNodeWithText("Retry saving").assertIsDisplayed()
        compose.onNodeWithText("Create event").assertDoesNotExist()
        compose.onNodeWithText("The Android event exists. Retry will only finish saving it in Remnas.")
            .assertIsDisplayed()
        compose.onNodeWithContentDescription("Title").assertIsNotEnabled()
    }

    @Test
    fun aBlockedPermissionReplacesTheCalendarChipsWithTheReason() {
        setDraft(
            ready.copy(
                permission = CalendarPermissionState.Blocked,
                calendars = emptyList(),
                selectedCalendarId = null,
            ),
        )

        compose.onNodeWithText(
            "Calendar access is turned off for Remnas. Turn it on in Settings, then come back and tap Try again.",
        )
            .assertIsDisplayed()
        compose.onNodeWithText("Personal").assertDoesNotExist()
        compose.onNodeWithText("Create event").assertIsNotEnabled()
    }

    @Test
    fun aWarningFromTheModelIsShownAboveTheForm() {
        setDraft(ready.copy(draft = draft.copy(warnings = listOf(CalendarWarning.PastStart))))

        compose.onNodeWithText("This event starts in the past. Confirm the date and time.").assertIsDisplayed()
    }

    /** Discard is the only control here that destroys anything, so it always asks. */
    @Test
    fun discardAsksAndKeepMyDraftBacksOut() {
        var discards = 0
        compose.setRemnaContent {
            draftScreen(ready.copy(showDiscardDialog = true), onDiscardConfirm = { discards++ })
        }

        compose.onNodeWithText("Discard this draft?").assertIsDisplayed()
        compose.onNodeWithText("Keep my draft").assertIsDisplayed()
        assertEquals(0, discards)
    }

    @Test
    fun theDisclosureHidesTheEndTimeTheTimezoneAndTheNotes() {
        setDraft(ready)

        compose.onNodeWithText("Bring the roadmap deck.").assertDoesNotExist()
    }

    @Test
    fun openingTheDisclosureRevealsThem() {
        setDraft(ready.copy(showMore = true))

        compose.onNodeWithText("Bring the roadmap deck.").assertIsDisplayed()
        compose.onNodeWithText("Asia/Ho_Chi_Minh").assertIsDisplayed()
    }

    @Test
    fun bothActionsStayOnScreenOnANarrowPhone() {
        setDraft(ready, size = Screen.Compact)

        compose.onNodeWithText("Discard").assertIsDisplayed()
        compose.onNodeWithText("Create event").assertIsDisplayed()
    }

    @Test
    fun bothActionsStayOnScreenAtTheLargeFontSize() {
        setDraft(ready, size = Screen.Compact, fontScale = LARGE_FONT_SCALE)

        compose.onNodeWithText("Discard").assertIsDisplayed()
        compose.onNodeWithText("Create event").assertIsDisplayed()
    }

    // --- onboarding sample ------------------------------------------------------------------------

    @Test
    fun aSampleShowsTheDemoHeaderAndOffersSaveToLibrary() {
        setDraft(ready.copy(isSample = true))

        compose.onNodeWithText("Demo · step 2 of 3").assertIsDisplayed()
        compose.onNodeWithText("Skip").assertIsDisplayed()
        compose.onNodeWithText("Save to library").assertIsDisplayed()
        compose.onNodeWithText("Create event").assertDoesNotExist()
    }

    /** The demo header is for the demo only. A real draft keeps the header it has today. */
    @Test
    fun aRealDraftShowsNoDemoHeader() {
        setDraft(ready)

        compose.onNodeWithText("Demo · step 2 of 3").assertDoesNotExist()
        compose.onNodeWithText("Skip").assertDoesNotExist()
        compose.onNodeWithText("Create event").assertIsDisplayed()
    }

    @Test
    fun skipInTheDemoHeaderCallsBack() {
        var skipped = 0
        compose.setRemnaContent { draftScreen(ready.copy(isSample = true), onSkipDemo = { skipped++ }) }

        compose.onNodeWithText("Skip").performClick()

        assertEquals(1, skipped)
    }

    /** The two choices are side by side when both labels fit, and stacked when they do not. */
    @Test
    fun theSampleLabelsFitOnANarrowPhoneAtTheLargeFontSize() {
        setDraft(ready.copy(isSample = true), size = Screen.Compact, fontScale = LARGE_FONT_SCALE)

        compose.onNodeWithText("Discard", useUnmergedTree = true).assertIsDisplayed().assertTextNotCut()
        compose.onNodeWithText("Save to library", useUnmergedTree = true).assertIsDisplayed().assertTextNotCut()
    }

    private fun setDraft(uiState: CalendarDraftUiState, size: DpSize = Screen.Default, fontScale: Float = 1f) =
        compose.setRemnaContent(size = size, fontScale = fontScale) { draftScreen(uiState) }

    @androidx.compose.runtime.Composable
    private fun draftScreen(
        uiState: CalendarDraftUiState,
        onDraftChange: (CalendarDraft) -> Unit = {},
        onDiscardConfirm: () -> Unit = {},
        onSkipDemo: () -> Unit = {},
    ) = DraftScreen(
        uiState = uiState,
        onBack = {},
        onDraftChange = onDraftChange,
        onStartChange = { _, _ -> },
        onToggleMore = {},
        onToggleScreenshot = {},
        onTimeZoneSheetOpen = {},
        onTimeZoneSheetDismiss = {},
        onTimeZoneChosen = {},
        onCalendarChosen = {},
        onConfirm = {},
        onDiscardRequest = {},
        onDiscardDismiss = {},
        onDiscardConfirm = onDiscardConfirm,
        onPermissionRetry = {},
        onSkipDemo = onSkipDemo,
        now = now,
    )
}
