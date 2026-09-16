package com.dong.remna.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.datastore.di.RemnaPreferencesStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Which Android calendar Remna writes events into. Replaces `readSelectedCalendar` /
 * `writeSelectedCalendar` in `expo/src/lib/flow-storage.ts`.
 *
 * A device preference, not account data: it is a `CalendarContract.Calendars._ID` and means nothing
 * on another device, which is why the file is excluded from backup. Null until the user has chosen
 * one; the calendar picker (M2) is what fills it in.
 */
@Singleton
class SelectedCalendarDataStore
@Inject
constructor(
    @param:RemnaPreferencesStore private val dataStore: DataStore<Preferences>,
) : SelectedCalendarStore {

    val calendarId: Flow<String?> = dataStore.data.map { preferences -> preferences[SELECTED_CALENDAR_ID] }

    override suspend fun read(): String? = calendarId.first()

    override suspend fun write(calendarId: String): AppResult<Unit> = dataStoreResultOf {
        dataStore.edit { preferences -> preferences[SELECTED_CALENDAR_ID] = calendarId }
    }

    /** For the case the chosen calendar has been removed from the device since it was picked. */
    suspend fun clear(): AppResult<Unit> = dataStoreResultOf {
        dataStore.edit { preferences -> preferences.remove(SELECTED_CALENDAR_ID) }
    }

    private companion object {
        val SELECTED_CALENDAR_ID = stringPreferencesKey("selected_calendar_id")
    }
}
