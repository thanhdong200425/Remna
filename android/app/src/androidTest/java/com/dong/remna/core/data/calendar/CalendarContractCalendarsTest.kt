package com.dong.remna.core.data.calendar

import android.content.ContentProviderOperation
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.CalendarContract
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.domain.calendar.NewCalendarEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The parts of [CalendarContractCalendars] that only a real `ContentResolver` can answer.
 *
 * The JVM suite uses `FakeAndroidCalendars`, which can only be "created" or "created nothing". It
 * cannot show what the provider does when one insert of a two-insert write fails, and that is the
 * case [CalendarContractCalendars.createEvent] is built around.
 *
 * Needs a device or emulator with at least one writable calendar. Without one the tests skip
 * rather than fail, because an empty calendar list is a device setup, not a bug in this code.
 */
@RunWith(AndroidJUnit4::class)
class CalendarContractCalendarsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val resolver get() = context.contentResolver
    private val calendars = CalendarContractCalendars(context, Dispatchers.IO)

    private val createdEventIds = mutableListOf<String>()

    /**
     * The calendar permissions are granted from outside, not by a rule.
     *
     * `GrantPermissionRule` needs `androidx.test:rules`, which is not in the version catalogue, and
     * `UiAutomation.grantRuntimePermission` is refused for this app. So the tests skip unless the
     * grant is already there. Grant it once per device with:
     *
     * ```
     * adb shell pm grant com.dong.remnas.debug android.permission.READ_CALENDAR
     * adb shell pm grant com.dong.remnas.debug android.permission.WRITE_CALENDAR
     * ```
     */
    @Before
    fun requireCalendarPermissions() {
        assumeTrue("Grant READ_CALENDAR and WRITE_CALENDAR first", calendars.hasPermission())
    }

    @After
    fun tearDown() = runBlocking {
        createdEventIds.forEach { id -> calendars.deleteEvent(id) }
    }

    @Test
    fun createEventWritesTheEventAndItsReminder() = runBlocking {
        val calendarId = firstWritableCalendarId()

        val created = calendars.createEvent(calendarId, event(reminderMinutes = REMINDER_MINUTES))

        val eventId = (created as AppResult.Success).data
        createdEventIds += eventId
        assertEquals(1, countRows(CalendarContract.Events.CONTENT_URI, "${CalendarContract.Events._ID} = $eventId"))
        assertEquals(
            1,
            countRows(
                CalendarContract.Reminders.CONTENT_URI,
                "${CalendarContract.Reminders.EVENT_ID} = $eventId AND " +
                    "${CalendarContract.Reminders.MINUTES} = $REMINDER_MINUTES",
            ),
        )
    }

    /** Zero is a reminder at the start time, not "no reminder", so it must still write a row. */
    @Test
    fun createEventWritesAReminderAtTheStartTime() = runBlocking {
        val calendarId = firstWritableCalendarId()

        val created = calendars.createEvent(calendarId, event(reminderMinutes = 0))

        val eventId = (created as AppResult.Success).data
        createdEventIds += eventId
        assertEquals(
            1,
            countRows(
                CalendarContract.Reminders.CONTENT_URI,
                "${CalendarContract.Reminders.EVENT_ID} = $eventId AND ${CalendarContract.Reminders.MINUTES} = 0",
            ),
        )
    }

    @Test
    fun deleteEventRemovesTheEvent() = runBlocking {
        val calendarId = firstWritableCalendarId()
        val eventId = (calendars.createEvent(calendarId, event(reminderMinutes = null)) as AppResult.Success).data

        val deleted = calendars.deleteEvent(eventId)

        assertEquals(AppResult.Success(Unit), deleted)
        assertEquals(0, countRows(CalendarContract.Events.CONTENT_URI, "${CalendarContract.Events._ID} = $eventId"))
    }

    /**
     * The reason `createEvent` uses `applyBatch` instead of two inserts.
     *
     * The batch here is the same shape the app sends — a valid event insert, then a second operation
     * — but the second one fails. If the provider committed each operation on its own, the event row
     * would stay behind while the caller was told the write failed. The caller reads that as
     * "nothing was created" and lets the user try again, which would then create a second event.
     */
    @Test
    fun aFailedOperationRollsBackTheWholeBatch() {
        val calendarId = runBlocking { firstWritableCalendarId() }
        val before = countRows(CalendarContract.Events.CONTENT_URI, TITLE_SELECTION)

        val operations = arrayListOf(
            ContentProviderOperation.newInsert(CalendarContract.Events.CONTENT_URI)
                .withValues(eventValues(calendarId))
                .build(),
            // An unknown table under the same authority. The provider rejects it while the event
            // insert above is already inside the batch's transaction.
            ContentProviderOperation.newInsert(Uri.parse("content://${CalendarContract.AUTHORITY}/not_a_table"))
                .withValue("probe", 1)
                .build(),
        )

        val failure = runCatching { resolver.applyBatch(CalendarContract.AUTHORITY, operations) }.exceptionOrNull()

        assertNotNull("The batch was expected to fail", failure)
        assertEquals(
            "The event row must not survive a failed batch",
            before,
            countRows(CalendarContract.Events.CONTENT_URI, TITLE_SELECTION),
        )
    }

    private suspend fun firstWritableCalendarId(): String {
        val available = calendars.writable()
        assumeTrue("This device has no writable calendar", available is AppResult.Success)
        val writable = (available as AppResult.Success).data
        assertTrue(writable.isNotEmpty())
        return writable.first().id
    }

    private fun event(reminderMinutes: Int?) = NewCalendarEvent(
        title = TEST_TITLE,
        startAtEpochMillis = START_AT,
        endAtEpochMillis = END_AT,
        timeZone = "Asia/Ho_Chi_Minh",
        location = "Meeting room 4A",
        notes = "Written by CalendarContractCalendarsTest",
        reminderMinutesBeforeStart = reminderMinutes,
    )

    private fun eventValues(calendarId: String) = ContentValues().apply {
        put(CalendarContract.Events.CALENDAR_ID, calendarId.toLong())
        put(CalendarContract.Events.TITLE, TEST_TITLE)
        put(CalendarContract.Events.DTSTART, START_AT)
        put(CalendarContract.Events.DTEND, END_AT)
        put(CalendarContract.Events.EVENT_TIMEZONE, "Asia/Ho_Chi_Minh")
    }

    private fun countRows(uri: Uri, selection: String): Int =
        resolver.query(uri, arrayOf("_id"), selection, null, null)?.use { cursor -> cursor.count } ?: 0

    private companion object {
        const val TEST_TITLE = "Remna instrumented test event"
        val TITLE_SELECTION = "${CalendarContract.Events.TITLE} = '$TEST_TITLE'"
        const val REMINDER_MINUTES = 30

        /** 2027-01-14 14:00 to 15:00 in Asia/Ho_Chi_Minh, far from any real event on the device. */
        const val START_AT = 1_800_687_600_000L
        const val END_AT = 1_800_691_200_000L
    }
}
