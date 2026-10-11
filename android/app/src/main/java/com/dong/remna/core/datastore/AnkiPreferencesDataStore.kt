package com.dong.remna.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.datastore.di.RemnaPreferencesStore
import com.dong.remna.core.domain.anki.AnkiDeck
import com.dong.remna.core.domain.anki.AnkiPreferences
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [AnkiPreferences] in the `remna_preferences` file, next to the chosen calendar.
 *
 * Like that calendar id, these are device preferences: the file is excluded from backup, because a
 * deck id means nothing on another phone.
 */
@Singleton
class AnkiPreferencesDataStore
@Inject
constructor(
    @param:RemnaPreferencesStore private val dataStore: DataStore<Preferences>,
) : AnkiPreferences {

    override suspend fun deck(): AnkiDeck? {
        val preferences = dataStore.data.first()
        val id = preferences[DECK_ID] ?: return null
        // The name is stored with the id, so the screens can show it with no call to AnkiDroid.
        return AnkiDeck(id = id, name = preferences[DECK_NAME].orEmpty())
    }

    override suspend fun setDeck(deck: AnkiDeck?): AppResult<Unit> = dataStoreResultOf {
        dataStore.edit { preferences ->
            if (deck == null) {
                preferences.remove(DECK_ID)
                preferences.remove(DECK_NAME)
            } else {
                preferences[DECK_ID] = deck.id
                preferences[DECK_NAME] = deck.name
            }
        }
    }

    override suspend fun saveToAnki(): Boolean = dataStore.data.first()[SAVE_TO_ANKI] ?: false

    override suspend fun setSaveToAnki(on: Boolean): AppResult<Unit> = dataStoreResultOf {
        dataStore.edit { preferences -> preferences[SAVE_TO_ANKI] = on }
    }

    override suspend fun noteTypeId(): Long? = dataStore.data.first()[NOTE_TYPE_ID]

    override suspend fun setNoteTypeId(id: Long): AppResult<Unit> = dataStoreResultOf {
        dataStore.edit { preferences -> preferences[NOTE_TYPE_ID] = id }
    }

    private companion object {
        val DECK_ID = longPreferencesKey("anki_deck_id")
        val DECK_NAME = stringPreferencesKey("anki_deck_name")
        val SAVE_TO_ANKI = booleanPreferencesKey("anki_save_words")
        val NOTE_TYPE_ID = longPreferencesKey("anki_note_type_id")
    }
}
