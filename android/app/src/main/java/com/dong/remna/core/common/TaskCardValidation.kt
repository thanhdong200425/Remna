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
fun validateTaskCard(card: TaskCard): Map<TaskField, FieldMessage> {
    val errors = mutableMapOf<TaskField, FieldMessage>()

    if (card.title.isNullOrBlank()) errors[TaskField.Title] = FieldMessage.Key.TitleRequired
    if (card.dueTime != null && card.dueDate == null) errors[TaskField.DueDate] = FieldMessage.Key.DueDateForTime
    card.title.tooLong(TITLE_LIMIT)?.let { errors[TaskField.Title] = it }
    card.note.tooLong(NOTE_LIMIT)?.let { errors[TaskField.Note] = it }

    return errors
}

/**
 * The checks of a reminder before Save, the same as in `reminder-draft.service.ts`. A reminder
 * needs a title, a date and a time. A time that has passed is not an error: the screen warns, and
 * the user decides.
 */
fun validateReminderCard(card: ReminderCard): Map<ReminderField, FieldMessage> {
    val errors = mutableMapOf<ReminderField, FieldMessage>()

    if (card.title.isNullOrBlank()) errors[ReminderField.Title] = FieldMessage.Key.TitleRequired
    if (card.date == null) errors[ReminderField.Date] = FieldMessage.Key.DateRequired
    if (card.time == null) errors[ReminderField.Time] = FieldMessage.Key.TimeRequired
    card.title.tooLong(TITLE_LIMIT)?.let { errors[ReminderField.Title] = it }
    card.note.tooLong(NOTE_LIMIT)?.let { errors[ReminderField.Note] = it }

    return errors
}

private fun String?.tooLong(limit: Int): FieldMessage? =
    if (this != null && length > limit) FieldMessage.TooLong(limit) else null

private const val TITLE_LIMIT = 200
private const val NOTE_LIMIT = 1_000
