@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.domain.calendar

import com.dong.remna.core.domain.library.SavedItem
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlin.time.Duration.Companion.minutes
import kotlin.time.ExperimentalTime

/**
 * How long the calendar event of a task or a reminder is. A calendar app needs an end, and 30
 * minutes reads as "a moment to do this" in a day view.
 */
val ITEM_EVENT_LENGTH = 30.minutes

/**
 * The calendar event "Add to calendar" writes for a task, or null for a task with no due date.
 *
 * With a due time, it is an event of [ITEM_EVENT_LENGTH] with an alert at the start. With only a
 * due date, it is an all-day event with no alert: there is no moment for an alert to ring.
 */
fun SavedItem.Task.calendarEvent(): NewCalendarEvent? {
    val date = dueDate ?: return null
    val time = dueTime ?: return allDayEvent(title, date, note)
    return timedEvent(title, date, time, timeZone, note)
}

/** The calendar event of a reminder: [ITEM_EVENT_LENGTH] long, with an alert at the start. */
fun SavedItem.Reminder.calendarEvent(): NewCalendarEvent = timedEvent(title, date, time, timeZone, note)

private fun timedEvent(
    title: String,
    date: LocalDate,
    time: LocalTime,
    zone: TimeZone,
    note: String?,
): NewCalendarEvent {
    val start = LocalDateTime(date, time).toInstant(zone)
    return NewCalendarEvent(
        title = title,
        startAtEpochMillis = start.toEpochMilliseconds(),
        endAtEpochMillis = (start + ITEM_EVENT_LENGTH).toEpochMilliseconds(),
        timeZone = zone.id,
        location = null,
        notes = note,
        reminderMinutesBeforeStart = 0,
    )
}

private fun allDayEvent(title: String, date: LocalDate, note: String?): NewCalendarEvent = NewCalendarEvent(
    title = title,
    startAtEpochMillis = date.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds(),
    endAtEpochMillis = date.plus(DatePeriod(days = 1)).atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds(),
    // Not `TimeZone.UTC.id`, which is "Z". The calendar provider expects the name "UTC".
    timeZone = "UTC",
    location = null,
    notes = note,
    reminderMinutesBeforeStart = null,
    allDay = true,
)
