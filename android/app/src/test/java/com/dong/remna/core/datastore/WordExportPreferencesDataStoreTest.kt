package com.dong.remna.core.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.domain.vocabulary.WordExportFormat
import com.dong.remna.core.domain.vocabulary.WordExportSeparator
import com.dong.remna.core.domain.vocabulary.isValidCustomWordSeparator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class WordExportPreferencesDataStoreTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `format survives a new preferences instance and invalid writes leave it unchanged`() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { temporaryFolder.newFile("export.preferences_pb") },
        )
        val store = WordExportPreferencesDataStore(dataStore)
        assertEquals(AppResult.Success(WordExportFormat()), store.read())
        for (format in listOf(
            WordExportFormat(WordExportSeparator.Comma),
            WordExportFormat(WordExportSeparator.Custom, "|"),
            WordExportFormat(WordExportSeparator.Tab, "|"),
        )) {
            assertEquals(AppResult.Success(Unit), store.write(format))
            assertEquals(AppResult.Success(format), WordExportPreferencesDataStore(dataStore).read())
        }
        assertTrue(store.write(WordExportFormat(WordExportSeparator.Custom, "||")) is AppResult.Failure)
        assertEquals(AppResult.Success(WordExportFormat(WordExportSeparator.Tab, "|")), store.read())
        dataStore.edit {
            it[stringPreferencesKey("word_export_separator")] = "Custom"
            it[stringPreferencesKey("word_export_custom_separator")] = "\n"
        }
        assertEquals(AppResult.Success(WordExportFormat()), store.read())
    }

    @Test
    fun `saved custom separator is read from disk after reopening DataStore`() = runTest {
        val file = temporaryFolder.newFile("restart.preferences_pb")
        val firstJob = SupervisorJob(backgroundScope.coroutineContext[kotlinx.coroutines.Job])
        val first = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(backgroundScope.coroutineContext + firstJob),
            produceFile = { file },
        )
        val saved = WordExportFormat(WordExportSeparator.Custom, "🙂")
        assertEquals(AppResult.Success(Unit), WordExportPreferencesDataStore(first).write(saved))
        firstJob.cancelAndJoin()
        val reopened = PreferenceDataStoreFactory.create(scope = backgroundScope, produceFile = { file })
        assertEquals(AppResult.Success(saved), WordExportPreferencesDataStore(reopened).read())
    }

    @Test
    fun `one Unicode character is allowed but empty multiple and line breaks are refused`() {
        listOf("|", ",", ";", " ", "🙂").forEach { assertTrue(it, isValidCustomWordSeparator(it)) }
        listOf("", "||", "a b", "\n", "\r", "\t", "\u2028", "\u2029", "\uD800").forEach {
            assertFalse(it, isValidCustomWordSeparator(it))
        }
    }
}
