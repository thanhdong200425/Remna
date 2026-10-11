@file:OptIn(ExperimentalTime::class)

package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.anki.AnkiAvailability
import com.dong.remna.core.domain.anki.AnkiDeck
import com.dong.remna.core.ui.anki.AnkiRefusal
import com.dong.remna.core.ui.anki.AnkiUiState
import com.dong.remna.core.ui.anki.SendToAnkiContent
import com.dong.remna.feature.library.ui.SavedItemPreviews
import com.dong.remna.feature.library.ui.detail.SavedItemDetailUiState
import com.dong.remna.feature.library.ui.detail.VocabularyItemDetailScreen
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.time.ExperimentalTime

class VocabularyItemDetailScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val loaded = SavedItemDetailUiState(item = SavedItemPreviews.word, loading = false)

    @Test
    fun theWordAndEveryPartOfItsCardAreOnScreen() {
        setDetail(loaded)

        compose.onNodeWithText("Saved word").assertIsDisplayed()
        compose.onNodeWithText("ubiquitous").assertIsDisplayed()
        compose.onNodeWithText("/juːˈbɪkwɪtəs/ · adjective").assertIsDisplayed()
        compose.onNodeWithText("Present everywhere at once.").assertIsDisplayed()
        compose.onNodeWithText("Screens are ubiquitous in modern offices.").assertIsDisplayed()
        compose.onNodeWithText("FROM THIS SENTENCE").assertIsDisplayed()
    }

    @Test
    fun aWordWithNoPronunciationOrPartOfSpeechDropsTheSubtitle() {
        setDetail(
            SavedItemDetailUiState(
                item = SavedItemPreviews.word.copy(pronunciation = null, partOfSpeech = null),
                loading = false,
            ),
        )

        compose.onNodeWithText("/juːˈbɪkwɪtəs/ · adjective").assertDoesNotExist()
        compose.onNodeWithText("ubiquitous").assertIsDisplayed()
    }

    @Test
    fun theLoadingShellSaysWhatItIsWaitingFor() {
        setDetail(SavedItemDetailUiState())

        compose.onNodeWithText("Loading word…").assertIsDisplayed()
    }

    @Test
    fun aFailedLoadShowsTheReasonAndARetry() {
        var retries = 0
        compose.setRemnaContent {
            VocabularyItemDetailScreen(
                uiState = SavedItemDetailUiState(loading = false, error = DomainError.Unreachable),
                onRetry = { retries++ },
            )
        }

        compose.onNodeWithText("Retry").performClick()

        assertEquals(1, retries)
    }

    @Test
    fun deleteAsksBeforeItDeletes() {
        var deletes = 0
        compose.setRemnaContent {
            VocabularyItemDetailScreen(uiState = loaded, onDelete = { deletes++ })
        }

        compose.onNodeWithText("Delete word and screenshot").performClick()
        assertEquals(0, deletes)

        compose.onNodeWithText("Delete vocabulary item?").assertIsDisplayed()
        compose.onNodeWithText("Delete").performClick()

        assertEquals(1, deletes)
    }

    @Test
    fun theDeleteActionStaysOnScreenOnANarrowPhone() {
        setDetail(loaded, size = Screen.Compact)

        compose.onNodeWithText("Delete word and screenshot").assertIsDisplayed()
    }

    @Test
    fun theDeleteActionStaysOnScreenAtTheLargeFontSize() {
        setDetail(loaded, size = Screen.Compact, fontScale = LARGE_FONT_SCALE)

        compose.onNodeWithText("Delete word and screenshot").assertIsDisplayed()
    }

    // Send to Anki (step 2). The action sits in the same slot the event screen uses.

    private val readyForAnki = AnkiUiState(availability = AnkiAvailability.Ready, deck = AnkiDeck(2, "English"))

    @Test
    fun theAnkiActionSitsAboveDelete() {
        setDetail(loaded, anki = readyForAnki)

        val send = compose.onNodeWithText("Send to Anki").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val delete = compose.onNodeWithText("Delete word and screenshot").fetchSemanticsNode().boundsInRoot
        assertTrue(send.bottom <= delete.top)
    }

    /** Before the word is loaded there is nothing to send, so there is no Anki action. */
    @Test
    fun theLoadingShellHasNoAnkiAction() {
        setDetail(SavedItemDetailUiState(), anki = readyForAnki)

        compose.onNodeWithText("Send to Anki").assertDoesNotExist()
    }

    @Test
    fun theDeleteActionStaysOnScreenWithTheAnkiActionOnANarrowPhone() {
        setDetail(loaded, size = Screen.Compact, anki = readyForAnki)

        compose.onNodeWithText("Send to Anki").assertIsDisplayed()
        compose.onNodeWithText("Deck: English").assertIsDisplayed()
        compose.onNodeWithText("Delete word and screenshot").assertIsDisplayed()
    }

    /** The tallest form of the action: a text, "Open settings", and the button. */
    @Test
    fun theDeleteActionStaysOnScreenWithABlockedAnkiPermissionAtTheLargeFontSize() {
        setDetail(
            loaded,
            size = Screen.Compact,
            fontScale = LARGE_FONT_SCALE,
            anki = AnkiUiState(availability = AnkiAvailability.PermissionNeeded, refusal = AnkiRefusal.Blocked),
        )

        compose.onNodeWithText("Open settings").assertIsDisplayed()
        compose.onNodeWithText("Send to Anki").assertIsDisplayed()
        compose.onNodeWithText("Delete word and screenshot").assertIsDisplayed()
    }

    private fun setDetail(
        uiState: SavedItemDetailUiState,
        size: DpSize = Screen.Default,
        fontScale: Float = 1f,
        anki: AnkiUiState? = null,
    ) = compose.setRemnaContent(size = size, fontScale = fontScale) {
        VocabularyItemDetailScreen(
            uiState = uiState,
            ankiAction = { anki?.let { SendToAnkiContent(uiState = it) } },
        )
    }
}
