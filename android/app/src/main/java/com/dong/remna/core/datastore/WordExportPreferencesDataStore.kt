package com.dong.remna.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.datastore.di.RemnaPreferencesStore
import com.dong.remna.core.domain.vocabulary.WordExportFormat
import com.dong.remna.core.domain.vocabulary.WordExportPreferences
import com.dong.remna.core.domain.vocabulary.WordExportSeparator
import com.dong.remna.core.domain.vocabulary.isValidCustomWordSeparator
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WordExportPreferencesDataStore
@Inject
constructor(
    @param:RemnaPreferencesStore private val dataStore: DataStore<Preferences>,
) : WordExportPreferences {
    override suspend fun read(): AppResult<WordExportFormat> = dataStoreResultOf {
        val stored = dataStore.data.first()
        val separator = WordExportSeparator.entries.firstOrNull { it.name == stored[SEPARATOR] }
            ?: WordExportSeparator.Tab
        val custom = stored[CUSTOM].orEmpty().takeIf(::isValidCustomWordSeparator).orEmpty()
        WordExportFormat(separator, custom).takeIf { it.valid } ?: WordExportFormat(custom = custom)
    }

    override suspend fun write(format: WordExportFormat): AppResult<Unit> = dataStoreResultOf {
        require(format.valid)
        require(format.custom.isEmpty() || isValidCustomWordSeparator(format.custom))
        dataStore.edit {
            it[SEPARATOR] = format.separator.name
            it[CUSTOM] = format.custom
        }
        Unit
    }

    private companion object {
        val SEPARATOR = stringPreferencesKey("word_export_separator")
        val CUSTOM = stringPreferencesKey("word_export_custom_separator")
    }
}
