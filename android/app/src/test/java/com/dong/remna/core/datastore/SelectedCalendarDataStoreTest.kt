package com.dong.remna.core.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.dong.remna.core.common.AppResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SelectedCalendarDataStoreTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `nothing is selected until something is written`() = runTest {
        assertNull(store().read())
    }

    @Test
    fun `the chosen calendar survives a write and a read`() = runTest {
        val store = store()

        assertEquals(AppResult.Success(Unit), store.write("7"))

        assertEquals("7", store.read())
    }

    /** For the case the chosen calendar has been removed from the device since it was picked. */
    @Test
    fun `clear forgets the choice`() = runTest {
        val store = store()
        store.write("7")

        store.clear()

        assertNull(store.read())
    }

    private fun TestScope.store() = SelectedCalendarDataStore(
        PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { temporaryFolder.newFile("remna_preferences.preferences_pb") },
        ),
    )
}
