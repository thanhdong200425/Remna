package com.dong.remna.core.data.analysis

import com.dong.remna.core.domain.reminder.ReminderCard
import com.dong.remna.core.domain.task.TaskCard
import kotlinx.serialization.Serializable

/**
 * The finalize body of a task. `task.schemas.ts` is the contract.
 *
 * **No default values**, for the reason written out in [ReservationDraftDto]: the server declares
 * every key `.nullable()` and not `.optional()`, so a missing key is a 422.
 *
 * The drafts of a task and of a reminder need no DTO. Their wire shape,
 * `{ candidates: [...], timeZone }`, is the shape of the domain types, which are decoded directly.
 */
@Serializable
data class TaskBodyDto(val title: String?, val dueDate: String?, val dueTime: String?, val note: String?)

/** The finalize body of a reminder. `reminder.schemas.ts` is the contract. No defaults, as above. */
@Serializable
data class ReminderBodyDto(val title: String?, val date: String?, val time: String?, val note: String?)

/** The values as the user typed them. The server trims them and turns a blank one into null. */
fun TaskCard.toBody(): TaskBodyDto = TaskBodyDto(title = title, dueDate = dueDate, dueTime = dueTime, note = note)

fun ReminderCard.toBody(): ReminderBodyDto = ReminderBodyDto(title = title, date = date, time = time, note = note)
