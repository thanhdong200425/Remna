package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.dong.remna.feature.library.ui.list.ExportWordsContent
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The export sheet of the library. New in step 2. */
class ExportWordsSheetTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theSheetSaysHowManyWordsAndWhatTheTextLooksLike() {
        compose.setRemnaContent { ExportWordsContent(wordCount = 12, tooLong = false) }

        compose.onNodeWithText("Export 12 words").assertIsDisplayed()
        compose
            .onNodeWithText(
                "One word per line: the word, a tab, then the definition. " +
                    "Paste it into Quizlet, Anki or a spreadsheet.",
            )
            .assertIsDisplayed()
        compose.onNodeWithText("Copy").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText("Share").assertIsDisplayed().assertIsEnabled()
    }

    @Test
    fun oneWordIsNotCalledWords() {
        compose.setRemnaContent { ExportWordsContent(wordCount = 1, tooLong = false) }

        compose.onNodeWithText("Export 1 word").assertIsDisplayed()
    }

    @Test
    fun copyAndShareCallBack() {
        val taps = mutableListOf<String>()
        compose.setRemnaContent {
            ExportWordsContent(wordCount = 12, tooLong = false, onCopy = {
                taps += "copy"
            }, onShare = { taps += "share" })
        }

        compose.onNodeWithText("Copy").performClick()
        compose.onNodeWithText("Share").performClick()

        assertEquals(listOf("copy", "share"), taps)
    }

    /** Android refuses a clipboard text or a share above about 1 MB. The sheet says so first. */
    @Test
    fun copyAndShareAreOffWhenTheTextIsTooLong() {
        val taps = mutableListOf<String>()
        compose.setRemnaContent {
            ExportWordsContent(wordCount = 1_840, tooLong = true, onCopy = { taps += "copy" }, onShare = {
                taps +=
                    "share"
            })
        }

        compose.onNodeWithText("Too many words to export at once.").assertIsDisplayed()
        compose.onNodeWithText("Copy").assertIsNotEnabled().performClick()
        compose.onNodeWithText("Share").assertIsNotEnabled().performClick()

        assertEquals(emptyList<String>(), taps)
    }

    @Test
    fun bothButtonsFitANarrowScreenWithLargeText() {
        compose.setRemnaContent(size = Screen.Compact, fontScale = LARGE_FONT_SCALE) {
            ExportWordsContent(wordCount = 1_840, tooLong = true)
        }

        compose.onNodeWithText("Export 1840 words").assertIsDisplayed()
        compose.onNodeWithText("Copy").assertIsDisplayed()
        compose.onNodeWithText("Share").assertIsDisplayed()
    }
}
