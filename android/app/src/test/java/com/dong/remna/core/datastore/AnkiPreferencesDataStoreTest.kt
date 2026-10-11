package com.dong.remna.core.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.domain.anki.AnkiDeck
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AnkiPreferencesDataStoreTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `nothing is remembered on a first run`() = runTest {
        val store = store()

        assertNull(store.deck())
        assertFalse(store.saveToAnki())
        assertNull(store.noteTypeId())
    }

    @Test
    fun `a written deck is read back with its name`() = runTest {
        val store = store()

        assertEquals(AppResult.Success(Unit), store.setDeck(AnkiDeck(id = 1728610000000, name = "English::Travel")))

        assertEquals(AnkiDeck(id = 1728610000000, name = "English::Travel"), store.deck())
    }

    /** For a deck that is no longer in AnkiDroid. */
    @Test
    fun `a null deck forgets the choice`() = runTest {
        val store = store()
        store.setDeck(AnkiDeck(id = 1, name = "Default"))

        store.setDeck(null)

        assertNull(store.deck())
    }

    @Test
    fun `the switch value and the note type are read back`() = runTest {
        val store = store()

        store.setSaveToAnki(true)
        store.setNoteTypeId(42)

        assertTrue(store.saveToAnki())
        assertEquals(42L, store.noteTypeId())
    }

    /** One file holds them all, so a write of one must leave the others alone. */
    @Test
    fun `turning the switch off keeps the deck`() = runTest {
        val store = store()
        store.setDeck(AnkiDeck(id = 2, name = "English"))
        store.setSaveToAnki(true)

        store.setSaveToAnki(false)

        assertFalse(store.saveToAnki())
        assertEquals(AnkiDeck(id = 2, name = "English"), store.deck())
    }

    private fun TestScope.store() = AnkiPreferencesDataStore(
        PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { temporaryFolder.newFile("remna_preferences.preferences_pb") },
        ),
    )
}
