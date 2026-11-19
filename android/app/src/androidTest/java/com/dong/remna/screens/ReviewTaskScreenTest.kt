package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.DpSize
import com.dong.remna.core.common.CalendarLabels
import com.dong.remna.core.common.FieldMessage
import com.dong.remna.core.domain.reminder.ReminderCard
import com.dong.remna.core.domain.reminder.ReminderDraft
import com.dong.remna.core.domain.task.TaskCard
import com.dong.remna.core.domain.task.TaskDraft
import com.dong.remna.core.domain.task.TaskField
import com.dong.remna.feature.draft.ui.reminder.ReviewReminderScreen
import com.dong.remna.feature.draft.ui.reminder.ReviewReminderUiState
import com.dong.remna.feature.draft.ui.task.ReviewTaskScreen
import com.dong.remna.feature.draft.ui.task.ReviewTaskUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The review screens of a task draft and a reminder draft. New in step 4. */
class ReviewTaskScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val report =
        TaskCard(title = "Send the report", dueDate = "2026-10-16", dueTime = "17:00", note = "Ask Lan")
    private val milk = TaskCard(title = "Buy milk")
    private val loaded = ReviewTaskUiState(draft = TaskDraft(listOf(report, milk), timeZone = "Asia/Ho_Chi_Minh"))

    @Test
    fun theFirstTaskFillsTheFields() {
        setTask(loaded)

        compose.onNodeWithText("Review task").assertIsDisplayed()
        compose.onNodeWithText("Send the report").assertIsDisplayed()
        compose.onNodeWithText(CalendarLabels.date("2026-10-16")!!).assertIsDisplayed()
        compose.onNodeWithText(CalendarLabels.time("17:00")!!).assertIsDisplayed()
        compose.onNodeWithText("Ask Lan").assertIsDisplayed()
        compose.onNodeWithText("Choose a different task").assertIsDisplayed()
    }

    @Test
    fun editingTheTitleHandsBackTheWholeCard() {
        var edited: TaskCard? = null
        compose.setRemnaContent { ReviewTaskScreen(uiState = loaded, onCardChange = { edited = it }) }

        compose.onNodeWithContentDescription("Title").performTextReplacement("Send the final report")

        assertEquals(report.copy(title = "Send the final report"), edited)
    }

    /** A picker cannot pick "no date", so this button is the way back to a task with no due date. */
    @Test
    fun theDueDateCanBeRemoved() {
        var edited: TaskCard? = null
        compose.setRemnaContent { ReviewTaskScreen(uiState = loaded, onCardChange = { edited = it }) }

        compose.onNodeWithText("Remove the due date").performClick()

        assertEquals(report.copy(dueDate = null, dueTime = null), edited)
    }

    @Test
    fun aTaskWithNoDueDateOffersNoRemoveButton() {
        setTask(ReviewTaskUiState(draft = TaskDraft(listOf(milk), timeZone = "Asia/Ho_Chi_Minh")))

        compose.onNodeWithText("Remove the due date").assertDoesNotExist()
        compose.onNodeWithText("Choose a different task").assertDoesNotExist()
    }

    @Test
    fun theFieldErrorAndTheNoticeShow() {
        setTask(
            loaded.copy(
                errors = mapOf(TaskField.DueDate to FieldMessage.Key.DueDateForTime),
                showInvalidNotice = true,
            ),
        )

        compose.onNodeWithText("Add a due date for this time.").assertIsDisplayed()
        compose.onNodeWithText("Add a title first.").assertIsDisplayed()
    }

    @Test
    fun saveStaysOnScreenOnANarrowPhoneAtTheLargeFontSize() {
        setTask(loaded, size = Screen.Compact, fontScale = LARGE_FONT_SCALE)

        compose.onNodeWithText("Save task").assertIsDisplayed()
        compose.onNodeWithText("Discard").assertIsDisplayed()
    }

    @Test
    fun aReminderInThePastShowsTheWarning() {
        compose.setRemnaContent {
            ReviewReminderScreen(
                uiState = ReviewReminderUiState(
                    draft = ReminderDraft(
                        listOf(ReminderCard(title = "Call mom", date = "2026-10-12", time = "08:00")),
                        timeZone = "Asia/Ho_Chi_Minh",
                    ),
                    isPast = true,
                ),
            )
        }

        compose.onNodeWithText("Review reminder").assertIsDisplayed()
        compose.onNodeWithText("Call mom").assertIsDisplayed()
        compose.onNodeWithText("This time has passed.").assertIsDisplayed()
        compose.onNodeWithText("Save reminder").assertIsDisplayed()
    }

    @Test
    fun aReminderWithNoTimeShowsThePlaceholder() {
        compose.setRemnaContent {
            ReviewReminderScreen(
                uiState = ReviewReminderUiState(
                    draft = ReminderDraft(
                        listOf(ReminderCard(title = "Pay rent", date = "2026-10-17")),
                        timeZone = "Asia/Ho_Chi_Minh",
                    ),
                ),
            )
        }

        compose.onNodeWithText("Pick a time").assertIsDisplayed()
    }

    private fun setTask(uiState: ReviewTaskUiState, size: DpSize = Screen.Default, fontScale: Float = 1f) =
        compose.setRemnaContent(size = size, fontScale = fontScale) { ReviewTaskScreen(uiState = uiState) }
}
