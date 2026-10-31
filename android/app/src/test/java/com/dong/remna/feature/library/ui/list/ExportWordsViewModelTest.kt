@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.dong.remna.feature.library.ui.list

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.vocabulary.WordExportFormat
import com.dong.remna.core.domain.vocabulary.WordExportPreferences
import com.dong.remna.core.domain.vocabulary.WordExportSeparator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ExportWordsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val preferences = FakePreferences()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `loads previous choice and never writes invalid custom input`() = runTest {
        val remembered = WordExportFormat(WordExportSeparator.Custom, "|")
        preferences.result = AppResult.Success(remembered)
        val model = ExportWordsViewModel(preferences)
        advanceUntilIdle()
        assertEquals(remembered, model.format.value)
        model.saveFormat(remembered.copy(custom = "||"))
        advanceUntilIdle()
        assertEquals(emptyList<WordExportFormat>(), preferences.writes)
        model.saveFormat(WordExportFormat(WordExportSeparator.Comma, "|"))
        advanceUntilIdle()
        assertEquals(listOf(WordExportFormat(WordExportSeparator.Comma, "|")), preferences.writes)
    }

    @Test
    fun `failed settings read falls back to Tab and a successful write clears the error`() = runTest {
        preferences.result = AppResult.Failure(DomainError.Unreachable)
        val model = ExportWordsViewModel(preferences)
        advanceUntilIdle()
        assertEquals(WordExportFormat(), model.format.value)
        assertTrue(model.settingsFailed.value)
        model.saveFormat(WordExportFormat(WordExportSeparator.Comma))
        advanceUntilIdle()
        assertFalse(model.settingsFailed.value)
    }

    @Test
    fun `failed write is reported without losing the current choice`() = runTest {
        val model = ExportWordsViewModel(preferences)
        advanceUntilIdle()
        preferences.failWrite = true
        model.saveFormat(WordExportFormat(WordExportSeparator.Comma))
        advanceUntilIdle()
        assertTrue(model.settingsFailed.value)
        assertEquals(WordExportSeparator.Comma, model.format.value?.separator)
    }

    private class FakePreferences : WordExportPreferences {
        var result: AppResult<WordExportFormat> = AppResult.Success(WordExportFormat())
        var failWrite = false
        val writes = mutableListOf<WordExportFormat>()
        override suspend fun read() = result
        override suspend fun write(format: WordExportFormat): AppResult<Unit> {
            writes += format
            return if (failWrite) AppResult.Failure(DomainError.Unreachable) else AppResult.Success(Unit)
        }
    }
}
