package com.dong.remna.core.common

import com.dong.remna.core.domain.reminder.ReminderCard
import com.dong.remna.core.domain.reminder.ReminderField
import com.dong.remna.core.domain.task.TaskCard
import com.dong.remna.core.domain.task.TaskField

/**
 * The checks of a task before Save. The server runs the same ones (`task-draft.service.ts`) and
 * sends its own `fieldErrors`. The messages are the server's, like those of a place.
 *
 * A task needs a title, and a due time needs a due date. The lengths are those of
 * `task.schemas.ts`.
 */
fun validateTaskCard(card: TaskCard): Map<TaskField, String> {
    val errors = mutableMapOf<TaskField, String>()

    if (card.title.isNullOrBlank()) errors[TaskField.Title] = TITLE_REQUIRED
    if (card.dueTime != null && card.dueDate == null) errors[TaskField.DueDate] = DUE_DATE_FOR_TIME
    card.title.tooLong(TITLE_LIMIT)?.let { errors[TaskField.Title] = it }
    card.note.tooLong(NOTE_LIMIT)?.let { errors[TaskField.Note] = it }

    return errors
}

/**
 * The checks of a reminder before Save, the same as in `reminder-draft.service.ts`. A reminder
 * needs a title, a date and a time. A time that has passed is not an error: the screen warns, and
 * the user decides.
 */
fun validateReminderCard(card: ReminderCard): Map<ReminderField, String> {
    val errors = mutableMapOf<ReminderField, String>()

    if (card.title.isNullOrBlank()) errors[ReminderField.Title] = TITLE_REQUIRED
    if (card.date == null) errors[ReminderField.Date] = DATE_REQUIRED
    if (card.time == null) errors[ReminderField.Time] = TIME_REQUIRED
    card.title.tooLong(TITLE_LIMIT)?.let { errors[ReminderField.Title] = it }
    card.note.tooLong(NOTE_LIMIT)?.let { errors[ReminderField.Note] = it }

    return errors
}

private fun String?.tooLong(limit: Int): String? =
    if (this != null && length > limit) "Keep this under $limit characters." else null

internal const val DUE_DATE_FOR_TIME = "Add a due date for this time."
internal const val DATE_REQUIRED = "Date is required."
internal const val TIME_REQUIRED = "Time is required."
private const val TITLE_LIMIT = 200
private const val NOTE_LIMIT = 1_000
