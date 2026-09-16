package com.dong.remna.core.testing

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.datastore.SelectedCalendarStore

/**
 * The remembered calendar, in memory.
 *
 * A real [com.dong.remna.core.datastore.SelectedCalendarDataStore] would work, but its file reads
 * finish on an IO thread the test scheduler cannot drive, so `advanceUntilIdle` returns before the
 * value has arrived and every assertion after it races the disk. The store itself is covered by
 * `SelectedCalendarDataStoreTest` against a real file, which is where that coverage belongs.
 */
class FakeSelectedCalendarStore(private var calendarId: String? = null) : SelectedCalendarStore {

    val written = mutableListOf<String>()

    override suspend fun read(): String? = calendarId

    override suspend fun write(calendarId: String): AppResult<Unit> {
        this.calendarId = calendarId
        written += calendarId
        return AppResult.Success(Unit)
    }
}
