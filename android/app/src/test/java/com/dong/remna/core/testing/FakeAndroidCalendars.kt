package com.dong.remna.core.testing

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.data.calendar.AndroidCalendars
import com.dong.remna.core.domain.calendar.NewCalendarEvent
import com.dong.remna.core.domain.calendar.WritableCalendar

/**
 * The device's calendars, scripted.
 *
 * `CalendarContract` needs a real `ContentResolver`, so without this the confirm sequence could only
 * be exercised on a device — and the confirm sequence is the part of M2 that must not be wrong. The
 * counters matter as much as the results: "a resumed flow creates no second event" is a claim about
 * how many times [createEvent] ran, not about what it returned.
 */
class FakeAndroidCalendars(private val journal: TestJournal? = null) : AndroidCalendars {

    var permissionGranted: Boolean = true
    var writableResult: AppResult<List<WritableCalendar>> = AppResult.Success(
        listOf(
            WritableCalendar(id = "1", title = "Personal", accountName = "me@example.com", isPrimary = true),
            WritableCalendar(id = "2", title = "Work", accountName = "me@work.example", isPrimary = false),
        ),
    )
    var createResult: AppResult<String> = AppResult.Success("event-1")
    var deleteResult: AppResult<Unit> = AppResult.Success(Unit)

    val createdEvents = mutableListOf<Pair<String, NewCalendarEvent>>()
    val deletedEventIds = mutableListOf<String>()
    var writableCalls = 0

    override fun hasPermission(): Boolean = permissionGranted

    override suspend fun writable(): AppResult<List<WritableCalendar>> {
        writableCalls++
        return writableResult
    }

    override suspend fun createEvent(calendarId: String, event: NewCalendarEvent): AppResult<String> {
        journal?.record("createEvent")
        createdEvents += calendarId to event
        (createResult as? AppResult.Success)?.let { existingEvents += it.data }
        return createResult
    }

    override suspend fun deleteEvent(eventId: String): AppResult<Unit> {
        journal?.record("deleteEvent")
        deletedEventIds += eventId
        if (deleteResult is AppResult.Success) existingEvents -= eventId
        return deleteResult
    }

    /** The events that exist. [createEvent] adds its id; a test removes one to delete it "by hand". */
    val existingEvents = mutableSetOf<String>()

    override suspend fun eventExists(eventId: String): AppResult<Boolean> {
        if (!permissionGranted) return AppResult.Failure(DomainError.CalendarPermissionRequired)
        return AppResult.Success(eventId in existingEvents)
    }

    fun denyPermission() {
        permissionGranted = false
        writableResult = AppResult.Failure(DomainError.CalendarPermissionRequired)
        createResult = AppResult.Failure(DomainError.CalendarPermissionRequired)
        deleteResult = AppResult.Failure(DomainError.CalendarPermissionRequired)
    }
}
