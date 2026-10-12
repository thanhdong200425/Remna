package com.dong.remna.core.data.calendar

import android.Manifest
import android.content.ContentProviderOperation
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.Dispatcher
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.common.RemnaDispatcher
import com.dong.remna.core.domain.calendar.NewCalendarEvent
import com.dong.remna.core.domain.calendar.WritableCalendar
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [AndroidCalendars] over `CalendarContract`.
 *
 * The provider is used directly rather than through a library because the event id it returns is
 * the thing the whole milestone hangs on: finalize stores it server-side, discard deletes by it, and
 * a lost one is an event stranded in the user's calendar with nothing pointing at it.
 *
 * Every method runs on the IO dispatcher — these are all `ContentResolver` round trips.
 */
@Singleton
class CalendarContractCalendars
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    @param:Dispatcher(RemnaDispatcher.IO) private val ioDispatcher: CoroutineDispatcher,
) : AndroidCalendars {

    private val resolver: ContentResolver get() = context.contentResolver

    override fun hasPermission(): Boolean = CALENDAR_PERMISSIONS.all { permission ->
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    override suspend fun writable(): AppResult<List<WritableCalendar>> {
        if (!hasPermission()) return AppResult.Failure(DomainError.CalendarPermissionRequired)

        return withContext(ioDispatcher) {
            runCatching { queryWritable() }.fold(
                onSuccess = { calendars ->
                    if (calendars.isEmpty()) {
                        AppResult.Failure(DomainError.NoWritableCalendar)
                    } else {
                        AppResult.Success(calendars)
                    }
                },
                onFailure = { cause -> AppResult.Failure(DomainError.Unknown(cause)) },
            )
        }
    }

    /**
     * The same filter `listWritableCalendars` applies in Expo, expressed in provider terms.
     *
     * `CAL_ACCESS_CONTRIBUTOR` is the level at which a calendar accepts new events, so it is the
     * floor. Invisible and unsynced calendars are excluded because an event written to one of them
     * would never appear anywhere the user looks — which is indistinguishable, to them, from Remna
     * having done nothing.
     */
    private fun queryWritable(): List<WritableCalendar> {
        val selection = "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ? AND " +
            "${CalendarContract.Calendars.VISIBLE} = 1 AND " +
            "${CalendarContract.Calendars.SYNC_EVENTS} = 1"

        val calendars = mutableListOf<WritableCalendar>()
        resolver.query(
            CalendarContract.Calendars.CONTENT_URI,
            CALENDAR_PROJECTION,
            selection,
            arrayOf(CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString()),
            "${CalendarContract.Calendars.IS_PRIMARY} DESC, ${CalendarContract.Calendars.CALENDAR_DISPLAY_NAME} ASC",
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getLong(CALENDAR_ID_INDEX).toString()
                val displayName = cursor.getString(CALENDAR_DISPLAY_NAME_INDEX).orEmpty()
                val accountName = cursor.getString(CALENDAR_ACCOUNT_NAME_INDEX).orEmpty()
                calendars += WritableCalendar(
                    id = id,
                    // A calendar with no display name is unusual but possible; the account address
                    // is the only other thing the user would recognise it by.
                    title = displayName.ifEmpty { accountName },
                    accountName = accountName,
                    isPrimary = cursor.getInt(CALENDAR_IS_PRIMARY_INDEX) == 1,
                )
            }
        }
        return calendars
    }

    /**
     * The event and its reminder in **one batch**, so either both rows exist or neither does.
     *
     * Two separate inserts would break the promise this method makes to its caller. The event row
     * lands first; if the reminder insert then failed, the method would report a failure while a
     * real event sat in the user's calendar with its id lost inside this function. The caller reads
     * that failure as "nothing was created", so the next tap would reserve again and insert a second
     * event — the duplicate appointment the confirm sequence exists to prevent.
     *
     * `applyBatch` closes that hole: `CalendarProvider2` runs the whole batch inside one SQLite
     * transaction, and a `null` uri from any operation raises `OperationApplicationException`, which
     * rolls the transaction back. So a failure here really does leave the calendar untouched.
     */
    override suspend fun createEvent(calendarId: String, event: NewCalendarEvent): AppResult<String> {
        if (!hasPermission()) return AppResult.Failure(DomainError.CalendarPermissionRequired)

        return withContext(ioDispatcher) {
            runCatching { applyEventBatch(calendarId, event) }.fold(
                onSuccess = { id ->
                    if (id == null) {
                        AppResult.Failure(DomainError.CalendarWriteFailed)
                    } else {
                        AppResult.Success(id)
                    }
                },
                onFailure = { cause -> AppResult.Failure(DomainError.Unknown(cause)) },
            )
        }
    }

    /** Null only when the provider answers with a result that carries no uri to read an id from. */
    private fun applyEventBatch(calendarId: String, event: NewCalendarEvent): String? {
        val operations = arrayListOf(
            ContentProviderOperation.newInsert(CalendarContract.Events.CONTENT_URI)
                .withValues(eventValues(calendarId, event))
                .build(),
        )
        // MINUTES counts backwards from the start, so the value is stored as-is — Expo's
        // `relativeOffset: -minutes` is the same number with the sign the other API wanted. Zero is a
        // real reminder, firing at the start time, so only null means no reminder row at all.
        event.reminderMinutesBeforeStart?.let { minutes ->
            operations += ContentProviderOperation.newInsert(CalendarContract.Reminders.CONTENT_URI)
                .withValues(reminderValues(minutes))
                // The event id does not exist yet. This reads it from the result of operation 0,
                // which is what makes one batch possible instead of two round trips.
                .withValueBackReference(CalendarContract.Reminders.EVENT_ID, EVENT_OPERATION_INDEX)
                .build()
        }

        val results = resolver.applyBatch(CalendarContract.AUTHORITY, operations)
        val uri = results.getOrNull(EVENT_OPERATION_INDEX)?.uri ?: return null
        return ContentUris.parseId(uri).toString()
    }

    private fun eventValues(calendarId: String, event: NewCalendarEvent) = ContentValues().apply {
        put(CalendarContract.Events.CALENDAR_ID, calendarId.toLong())
        put(CalendarContract.Events.TITLE, event.title)
        // Epoch milliseconds, resolved by the server in the draft's own zone. EVENT_TIMEZONE
        // is what the calendar app uses to render them back as a wall clock.
        put(CalendarContract.Events.DTSTART, event.startAtEpochMillis)
        put(CalendarContract.Events.DTEND, event.endAtEpochMillis)
        put(CalendarContract.Events.EVENT_TIMEZONE, event.timeZone)
        event.location?.let { put(CalendarContract.Events.EVENT_LOCATION, it) }
        event.notes?.let { put(CalendarContract.Events.DESCRIPTION, it) }
        put(CalendarContract.Events.HAS_ALARM, if (event.reminderMinutesBeforeStart == null) 0 else 1)
        if (event.allDay) put(CalendarContract.Events.ALL_DAY, 1)
    }

    private fun reminderValues(minutes: Int) = ContentValues().apply {
        put(CalendarContract.Reminders.MINUTES, minutes)
        put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
    }

    override suspend fun deleteEvent(eventId: String): AppResult<Unit> {
        if (!hasPermission()) return AppResult.Failure(DomainError.CalendarPermissionRequired)

        return withContext(ioDispatcher) {
            runCatching {
                val id = eventId.toLongOrNull() ?: return@runCatching Unit
                resolver.delete(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, id), null, null)
                // The row count is deliberately ignored. Zero means the event was already gone,
                // which is the state the caller wanted; treating it as a failure would trap the user
                // with a draft they cannot discard because they tidied up their calendar by hand.
                Unit
            }.fold(
                onSuccess = { AppResult.Success(Unit) },
                onFailure = { cause -> AppResult.Failure(DomainError.Unknown(cause)) },
            )
        }
    }

    override suspend fun eventExists(eventId: String): AppResult<Boolean> {
        if (!hasPermission()) return AppResult.Failure(DomainError.CalendarPermissionRequired)
        val id = eventId.toLongOrNull() ?: return AppResult.Success(false)

        return withContext(ioDispatcher) {
            runCatching {
                resolver.query(
                    ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, id),
                    arrayOf(CalendarContract.Events._ID),
                    "${CalendarContract.Events.DELETED} = 0",
                    null,
                    null,
                )?.use { cursor -> cursor.count > 0 } ?: false
            }.fold(
                onSuccess = { AppResult.Success(it) },
                onFailure = { cause -> AppResult.Failure(DomainError.Unknown(cause)) },
            )
        }
    }

    companion object {
        val CALENDAR_PERMISSIONS = arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)

        /** The event is always the first operation in the batch, and the reminder points back at it. */
        private const val EVENT_OPERATION_INDEX = 0

        private val CALENDAR_PROJECTION = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.IS_PRIMARY,
        )
        private const val CALENDAR_ID_INDEX = 0
        private const val CALENDAR_DISPLAY_NAME_INDEX = 1
        private const val CALENDAR_ACCOUNT_NAME_INDEX = 2
        private const val CALENDAR_IS_PRIMARY_INDEX = 3
    }
}
