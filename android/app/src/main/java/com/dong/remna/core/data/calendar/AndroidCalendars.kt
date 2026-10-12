package com.dong.remna.core.data.calendar

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.domain.calendar.NewCalendarEvent
import com.dong.remna.core.domain.calendar.WritableCalendar

/**
 * Remna's window onto the device's calendars.
 *
 * An interface rather than the implementation directly, for the usual reason plus a specific one:
 * `CalendarContract` needs a real `ContentResolver`, so the confirm sequence would otherwise be
 * untestable off-device — and the confirm sequence is the part of M2 that must not be wrong.
 * `FakeAndroidCalendars` stands in for it in the JVM suite.
 *
 * Replaces `expo/src/integrations/android-calendar.ts`.
 */
interface AndroidCalendars {

    /**
     * Whether both calendar permissions are granted right now.
     *
     * Synchronous and cheap, because the draft screen asks on every recomposition that matters. It
     * only *reads* the grant — asking for it is the UI's job, since only an Activity can show the
     * system dialog.
     */
    fun hasPermission(): Boolean

    /**
     * Every calendar Remna may write into, primary first.
     *
     * Fails with [com.dong.remna.core.common.DomainError.CalendarPermissionRequired] when the grant
     * is missing, and with `NoWritableCalendar` when the query succeeds but finds nothing usable —
     * two different problems with two different answers for the user.
     */
    suspend fun writable(): AppResult<List<WritableCalendar>>

    /**
     * Inserts the event and its reminder, and returns the new `CalendarContract.Events._ID`.
     *
     * **A failure means no event was created.** The caller relies on this: it stores nothing and
     * lets the user try again, so an implementation that left a half-created event behind would give
     * the user two of the same appointment on the second tap. Insert the event and its reminder in
     * one batch, or delete what was already written before reporting the failure.
     */
    suspend fun createEvent(calendarId: String, event: NewCalendarEvent): AppResult<String>

    /**
     * Deletes an event by id.
     *
     * **An event that is already gone is a success**, not a failure. The user may well have deleted
     * it by hand in their calendar app, and refusing to clean up Remna's side because the work was
     * already done would leave them stuck with a draft they cannot discard.
     */
    suspend fun deleteEvent(eventId: String): AppResult<Unit>

    /**
     * Whether the event is still in the calendar. False for an event the user deleted, also one the
     * provider only marked as deleted and has not synced away yet.
     */
    suspend fun eventExists(eventId: String): AppResult<Boolean>
}
