@file:OptIn(ExperimentalTime::class)

package com.dong.remna.screens

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextLayoutResult
import com.dong.remna.core.domain.vocabulary.WordExportFormat
import com.dong.remna.core.domain.vocabulary.WordExportSeparator
import com.dong.remna.feature.library.ui.SavedItemPreviews
import com.dong.remna.feature.library.ui.list.ExportWordsContent
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.time.ExperimentalTime

class ExportWordsSheetTest {
    @get:Rule
    val compose = createComposeRule()
    private val words = listOf(SavedItemPreviews.word.copy(term = "resilient", definition = "Able to recover."))

    @Test
    fun previewAndBothActionsUseTheChosenSeparator() {
        val copied = mutableListOf<String>()
        val shared = mutableListOf<String>()
        compose.setRemnaContent {
            ExportWordsContent(words = words, onCopy = { copied += it }, onShare = { shared += it })
        }
        compose.onNodeWithText("Export 1 word").assertIsDisplayed()
        compose.onNodeWithTag("export_preview").assertTextEquals("resilient\tAble to recover.")
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithTag("export_preview").performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
            it(layouts)
        }
        // Regression: Android previously laid out the tab with no visible gap.
        val tab = layouts.single().layoutInput.text.text.indexOf('\t')
        assertTrue(layouts.single().getBoundingBox(tab).width > 0f)
        compose.onNodeWithText("Comma").performClick()
        compose.onNodeWithTag("export_preview").assertTextEquals("resilient,Able to recover.")
        compose.onNodeWithText("Copy").assertIsEnabled().performClick()
        compose.onNodeWithText("Share").assertIsEnabled().performClick()
        assertEquals(listOf("resilient,Able to recover."), copied)
        assertEquals(copied, shared)
    }

    @Test
    fun customRequiresExactlyOneCharacterAndUpdatesBothActions() {
        val saved = mutableListOf<WordExportFormat>()
        val copied = mutableListOf<String>()
        val shared = mutableListOf<String>()
        compose.setRemnaContent {
            ExportWordsContent(words = words, onFormatChange = { saved += it }, onCopy = { copied += it }, onShare = {
                shared +=
                    it
            })
        }
        compose.onNodeWithText("Custom").performClick()
        compose.onNodeWithText("Copy").assertIsNotEnabled()
        compose.onNodeWithText("Share").assertIsNotEnabled()
        val field = compose.onNodeWithContentDescription("Custom separator")
        field.performTextReplacement("||")
        compose.onNodeWithText("Copy").assertIsNotEnabled()
        field.performTextReplacement("|")
        compose.onNodeWithTag("export_preview").assertTextEquals("resilient|Able to recover.")
        compose.onNodeWithText("Copy").performClick()
        compose.onNodeWithText("Share").performClick()
        assertEquals(listOf("resilient|Able to recover."), copied)
        assertEquals(copied, shared)
        assertEquals(listOf(WordExportFormat(WordExportSeparator.Custom, "|")), saved)
        field.performTextReplacement("")
        compose.onNodeWithTag("export_preview").assertTextEquals("")
        compose.onNodeWithText("Copy").assertIsNotEnabled()
        compose.onNodeWithText("Tab").performClick()
        compose.onNodeWithTag("export_preview").assertTextEquals("resilient\tAble to recover.")
        compose.onNodeWithText("Copy").assertIsEnabled()
    }

    @Test
    fun restoresSavedCustomFormat() {
        compose.setRemnaContent {
            ExportWordsContent(words = words, initialFormat = WordExportFormat(WordExportSeparator.Custom, ";"))
        }
        compose.onNodeWithTag("export_preview").assertTextEquals("resilient;Able to recover.")
    }

    @Test
    fun exportLimitUsesTheCurrentFormattedText() {
        val longWords = listOf(words.first().copy(definition = "x".repeat(100_000)))
        compose.setRemnaContent { ExportWordsContent(words = longWords) }
        compose.onNodeWithText("Copy").assertIsNotEnabled()
        compose.onNodeWithText("Share").assertIsNotEnabled()
    }

    @Test
    fun controlsAndActionsFitANarrowScreenWithLargeText() {
        compose.setRemnaContent(size = Screen.Compact, fontScale = LARGE_FONT_SCALE) {
            ExportWordsContent(words = words, initialFormat = WordExportFormat(WordExportSeparator.Custom, "|"))
        }
        compose.onNodeWithText("Export 1 word").assertIsDisplayed()
        compose.onNodeWithText("Copy").assertIsDisplayed()
        compose.onNodeWithText("Share").assertIsDisplayed()
    }

    @Test
    fun refusedExportKeepsActionsDisabled() {
        compose.setRemnaContent { ExportWordsContent(words = words, tooLong = true) }
        compose.onNodeWithText("Copy").assertIsNotEnabled()
        compose.onNodeWithText("Share").assertIsNotEnabled()
    }
}
