package com.dong.remna.core.datastore

import com.dong.remna.core.common.AppResult

/**
 * Which Android calendar Remna writes events into.
 *
 * An interface over [SelectedCalendarDataStore] for the same reason [com.dong.remna.core.data.calendar.AndroidCalendars]
 * is one: without it the draft screen could only be tested against a real DataStore, whose file
 * reads complete on an IO thread that a test scheduler cannot see — so `advanceUntilIdle` returns
 * before the calendar has been chosen and every assertion races it.
 *
 * Deliberately smaller than the class behind it. This is the half the draft screen needs; the flow
 * and the clear stay on the implementation until something asks for them.
 */
interface SelectedCalendarStore {

    /** The remembered `CalendarContract.Calendars._ID`, or null on a first run. */
    suspend fun read(): String?

    /** Remembers [calendarId] for next time. Written just before reserving, so a failed confirm still keeps the choice. */
    suspend fun write(calendarId: String): AppResult<Unit>
}
