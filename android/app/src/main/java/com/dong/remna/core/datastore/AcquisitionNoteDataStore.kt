package com.dong.remna.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.datastore.di.RemnaPreferencesStore
import com.dong.remna.core.domain.onboarding.AcquisitionNoteStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [AcquisitionNoteStore] in the `remna_preferences` file, next to the onboarding progress.
 *
 * The file is excluded from backup, so the text never leaves the phone except through
 * `POST /feedback`.
 */
@Singleton
class AcquisitionNoteDataStore
@Inject
constructor(
    @param:RemnaPreferencesStore private val dataStore: DataStore<Preferences>,
) : AcquisitionNoteStore {

    override val pendingNote: Flow<String?> = dataStore.data.map { it[NOTE] }

    override suspend fun save(note: String): AppResult<Unit> = dataStoreResultOf {
        dataStore.edit { it[NOTE] = note }
    }

    override suspend fun clear(): AppResult<Unit> = dataStoreResultOf {
        dataStore.edit { it.remove(NOTE) }
    }

    private companion object {
        val NOTE = stringPreferencesKey("acquisition_other_note")
    }
}
