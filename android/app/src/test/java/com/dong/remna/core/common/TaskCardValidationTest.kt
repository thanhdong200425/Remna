package com.dong.remna.core.common

import com.dong.remna.core.domain.reminder.ReminderCard
import com.dong.remna.core.domain.reminder.ReminderField
import com.dong.remna.core.domain.task.TaskCard
import com.dong.remna.core.domain.task.TaskField
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The messages are the ones of `task-draft.service.ts` and `reminder-draft.service.ts`. */
class TaskCardValidationTest {

    @Test
    fun `a task with only a title is valid`() {
        assertTrue(validateTaskCard(TaskCard(title = "Buy milk")).isEmpty())
    }

    @Test
    fun `a task needs a title`() {
        assertEquals(mapOf(TaskField.Title to FieldMessage.Key.TitleRequired), validateTaskCard(TaskCard(title = " ")))
    }

    /** A time with no day is no moment at all. The error is on the date, the field to fill in. */
    @Test
    fun `a due time needs a due date`() {
        assertEquals(
            mapOf(TaskField.DueDate to FieldMessage.Key.DueDateForTime),
            validateTaskCard(TaskCard(title = "Pay", dueTime = "17:00")),
        )
    }

    @Test
    fun `a long title or note is too long`() {
        val errors = validateTaskCard(TaskCard(title = "x".repeat(201), note = "y".repeat(1_001)))

        assertEquals(setOf(TaskField.Title, TaskField.Note), errors.keys)
    }

    @Test
    fun `a reminder needs a title, a date and a time`() {
        assertEquals(
            mapOf(
                ReminderField.Title to FieldMessage.Key.TitleRequired,
                ReminderField.Date to FieldMessage.Key.DateRequired,
                ReminderField.Time to FieldMessage.Key.TimeRequired,
            ),
            validateReminderCard(ReminderCard()),
        )
    }

    @Test
    fun `a full reminder is valid, also one in the past`() {
        assertTrue(validateReminderCard(ReminderCard(title = "Call", date = "2020-01-01", time = "08:00")).isEmpty())
    }
}
