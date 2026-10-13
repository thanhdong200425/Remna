@file:OptIn(ExperimentalTime::class)

package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import com.dong.remna.core.common.CalendarLabels
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.handoff.HandOff
import com.dong.remna.feature.library.ui.SavedItemPreviews
import com.dong.remna.feature.library.ui.detail.CalendarAccess
import com.dong.remna.feature.library.ui.detail.ReminderItemDetailScreen
import com.dong.remna.feature.library.ui.detail.SavedItemDetailUiState
import com.dong.remna.feature.library.ui.detail.TaskItemDetailScreen
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import kotlin.time.ExperimentalTime

/** The screens of a saved task and a saved reminder. New in step 4. */
class TaskItemDetailScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val task = SavedItemPreviews.task
    private val reminder = SavedItemPreviews.reminder
    private val due = CalendarLabels.localDateTime(task.dueDate!!, task.dueTime!!)

    @Test
    fun everyFieldOfTheSavedTaskIsOnScreen() {
        setTask(SavedItemDetailUiState(item = task, loading = false))

        compose.onNodeWithText("Saved task").assertIsDisplayed()
        compose.onNodeWithText("TASK").assertIsDisplayed()
        compose.onNodeWithText("Send the sales report").assertIsDisplayed()
        compose.onNodeWithText(due).assertIsDisplayed()
        compose.onNodeWithText("Ask Lan for the numbers first.").assertIsDisplayed()
        compose.onNodeWithText("Add to calendar").assertIsDisplayed()
        compose.onNodeWithText("Send to a to-do app").assertIsDisplayed()
    }

    /** A task with no due date has no event, so the calendar button is not there. */
    @Test
    fun aTaskWithNoDueDateOffersOnlyTheShareButton() {
        setTask(SavedItemDetailUiState(item = task.copy(dueDate = null, dueTime = null), loading = false))

        compose.onNodeWithText("No due date").assertIsDisplayed()
        compose.onNodeWithText("Add to calendar").assertDoesNotExist()
        compose.onNodeWithText("Send to a to-do app").assertIsDisplayed()
    }

    @Test
    fun theShareButtonHandsBackTheTitleTheDueLineAndTheNote() {
        val handOffs = mutableListOf<HandOff>()
        compose.setRemnaContent {
            TaskItemDetailScreen(uiState = SavedItemDetailUiState(item = task, loading = false), onHandOff = {
                handOffs +=
                    it
            })
        }

        compose.onNodeWithText("Send to a to-do app").performClick()

        assertEquals(
            listOf<HandOff>(HandOff.ShareText("Send the sales report\nDue: $due\nAsk Lan for the numbers first.")),
            handOffs,
        )
    }

    @Test
    fun addToCalendarCallsBack() {
        var adds = 0
        compose.setRemnaContent {
            TaskItemDetailScreen(uiState = SavedItemDetailUiState(item = task, loading = false), onAddToCalendar = {
                adds++
            })
        }

        compose.onNodeWithText("Add to calendar").performClick()

        assertEquals(1, adds)
    }

    /** After "Add to calendar", the same place opens the event. */
    @Test
    fun aTaskInTheCalendarOpensItsEvent() {
        val handOffs = mutableListOf<HandOff>()
        compose.setRemnaContent {
            TaskItemDetailScreen(
                uiState = SavedItemDetailUiState(item = task.copy(calendarEventId = "4021"), loading = false),
                onHandOff = { handOffs += it },
            )
        }

        compose.onNodeWithText("In your calendar, with an alert at the time.").assertIsDisplayed()
        compose.onNodeWithText("Add to calendar").assertDoesNotExist()
        compose.onNodeWithText("Open in calendar").performClick()

        assertEquals(listOf<HandOff>(HandOff.CalendarEvent("4021")), handOffs)
    }

    @Test
    fun aBlockedPermissionPointsToTheSettings() {
        setTask(SavedItemDetailUiState(item = task, loading = false, calendarAccess = CalendarAccess.Blocked))

        compose.onNodeWithText(
            "Calendar access is turned off for Remnas. Turn it on in Settings, then tap Add to calendar again.",
        ).assertIsDisplayed()
        compose.onNodeWithText("Open settings").assertIsDisplayed()
    }

    /** The scaffold would call this a failed delete. This screen says what failed. */
    @Test
    fun aFailedCalendarWriteSaysSo() {
        setTask(SavedItemDetailUiState(item = task, loading = false, calendarError = DomainError.CalendarWriteFailed))

        compose.onNodeWithText("Android would not add this to your calendar. Tap Add to calendar again.")
            .assertIsDisplayed()
    }

    @Test
    fun deleteAsksAndSaysTheCalendarEventGoesToo() {
        var deletes = 0
        compose.setRemnaContent {
            TaskItemDetailScreen(uiState = SavedItemDetailUiState(item = task, loading = false), onDelete = {
                deletes++
            })
        }

        compose.onNodeWithText("Delete task and screenshot").performClick()
        compose.onNodeWithText("Delete task?").assertIsDisplayed()
        compose.onNodeWithText(
            "Remnas will delete the saved task and its screenshot. If you added it to your calendar, that event is deleted too.",
        ).assertIsDisplayed()
        compose.onNodeWithText("Delete").performClick()

        assertEquals(1, deletes)
    }

    @Test
    fun everyActionStaysOnScreenOnANarrowPhoneAtTheLargeFontSize() {
        setTask(
            SavedItemDetailUiState(item = task, loading = false),
            size = Screen.Compact,
            fontScale = LARGE_FONT_SCALE,
        )

        compose.onNodeWithText("Add to calendar").assertIsDisplayed()
        compose.onNodeWithText("Send to a to-do app").assertIsDisplayed()
        compose.onNodeWithText("Delete task and screenshot").assertIsDisplayed()
    }

    @Test
    fun theReminderScreenShowsItsMomentAndItsButtons() {
        compose.setRemnaContent {
            ReminderItemDetailScreen(
                uiState = SavedItemDetailUiState(item = reminder.copy(calendarEventId = null), loading = false),
            )
        }

        compose.onNodeWithText("Saved reminder").assertIsDisplayed()
        compose.onNodeWithText("REMINDER").assertIsDisplayed()
        compose.onNodeWithText(CalendarLabels.localDateTime(reminder.date, reminder.time)).assertIsDisplayed()
        compose.onNodeWithText("Add to calendar").assertIsDisplayed()
        compose.onNodeWithText("Send to a reminder app").assertIsDisplayed()
    }

    @Test
    fun theReminderShareTextSaysWhen() {
        val handOffs = mutableListOf<HandOff>()
        compose.setRemnaContent {
            ReminderItemDetailScreen(
                uiState = SavedItemDetailUiState(item = reminder, loading = false),
                onHandOff = { handOffs += it },
            )
        }

        compose.onNodeWithText("Send to a reminder app").performClick()

        val moment = CalendarLabels.localDateTime(reminder.date, reminder.time)
        assertEquals(listOf<HandOff>(HandOff.ShareText("Call mom\nWhen: $moment")), handOffs)
    }

    private fun setTask(uiState: SavedItemDetailUiState, size: DpSize = Screen.Default, fontScale: Float = 1f) =
        compose.setRemnaContent(size = size, fontScale = fontScale) { TaskItemDetailScreen(uiState = uiState) }
}
