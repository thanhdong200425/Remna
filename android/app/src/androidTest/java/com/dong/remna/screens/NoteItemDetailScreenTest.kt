@file:OptIn(ExperimentalTime::class)

package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.DpSize
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.handoff.HandOff
import com.dong.remna.feature.library.ui.SavedItemPreviews
import com.dong.remna.feature.library.ui.detail.NoteItemDetailScreen
import com.dong.remna.feature.library.ui.detail.SavedItemDetailUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import kotlin.time.ExperimentalTime

/** The screen of a saved note. New in step 5. */
class NoteItemDetailScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val note = SavedItemPreviews.note
    private val loaded = SavedItemDetailUiState(item = note, loading = false)

    @Test
    fun everyFieldOfTheSavedNoteIsOnScreen() {
        setDetail(loaded)

        compose.onNodeWithText("Saved note").assertIsDisplayed()
        compose.onNodeWithText("NOTE").assertIsDisplayed()
        compose.onNodeWithText("Overnight oats").assertIsDisplayed()
        compose.onNodeWithText("Mix, then chill overnight.", substring = true).assertIsDisplayed()
        compose.onNodeWithText("https://example.com/overnight-oats").assertIsDisplayed()
        compose.onNodeWithText("Send to a notes app").assertIsDisplayed()
    }

    /** A note needs a text or a link. The title and one of the two can be missing. */
    @Test
    fun aNoteWithOnlyATextShowsNoTitleAndNoLinkRow() {
        setDetail(SavedItemDetailUiState(item = note.copy(title = null, links = emptyList()), loading = false))

        compose.onNodeWithText("Overnight oats").assertDoesNotExist()
        compose.onNodeWithText("https://example.com/overnight-oats").assertDoesNotExist()
        compose.onNodeWithText("Mix, then chill overnight.", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Send to a notes app").assertIsDisplayed()
    }

    @Test
    fun aNoteWithOnlyALinkShowsTheLink() {
        setDetail(SavedItemDetailUiState(item = note.copy(title = null, text = null), loading = false))

        compose.onNodeWithText("https://example.com/overnight-oats").assertIsDisplayed()
        compose.onNodeWithText("Send to a notes app").assertIsDisplayed()
    }

    @Test
    fun sendToANotesAppHandsBackTheTitleTheTextAndTheLink() {
        val handOffs = mutableListOf<HandOff>()
        compose.setRemnaContent { NoteItemDetailScreen(uiState = loaded, onHandOff = { handOffs += it }) }

        compose.onNodeWithText("Send to a notes app").performClick()

        assertEquals(
            listOf<HandOff>(
                HandOff.ShareText(
                    "Overnight oats\n\n" +
                        "½ cup rolled oats\n½ cup milk\n1 tbsp chia seeds\nMix, then chill overnight.\n\n" +
                        "https://example.com/overnight-oats",
                ),
            ),
            handOffs,
        )
    }

    @Test
    fun aTapOnALinkHandsBackThatLinkForTheBrowser() {
        val handOffs = mutableListOf<HandOff>()
        val two = note.copy(links = listOf("https://example.com/overnight-oats", "https://example.org/chia"))
        compose.setRemnaContent {
            NoteItemDetailScreen(
                uiState = SavedItemDetailUiState(item = two, loading = false),
                onHandOff = { handOffs += it },
            )
        }

        compose.onNodeWithText("https://example.org/chia").performScrollTo().performClick()

        assertEquals(listOf<HandOff>(HandOff.OpenLink("https://example.org/chia")), handOffs)
    }

    /**
     * The server stores only web links. If a wrong value is in the database, the row shows it and
     * a tap opens nothing.
     */
    @Test
    fun aTapOnAValueThatIsNotAWebLinkOpensNothing() {
        val handOffs = mutableListOf<HandOff>()
        val wrong = note.copy(links = listOf("javascript:alert(1)"))
        compose.setRemnaContent {
            NoteItemDetailScreen(
                uiState = SavedItemDetailUiState(item = wrong, loading = false),
                onHandOff = { handOffs += it },
            )
        }

        compose.onNodeWithText("javascript:alert(1)").performScrollTo().performClick()

        assertEquals(emptyList<HandOff>(), handOffs)
    }

    /** A phone with no browser, or no app that takes text. The note stays on the screen. */
    @Test
    fun theNoAppMessageShowsUnderTheNote() {
        setDetail(loaded.copy(error = DomainError.NoAppForHandOff))

        compose.onNodeWithText("No app on this phone can open this.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Overnight oats").assertExists()
    }

    @Test
    fun theLoadingShellSaysWhatItIsWaitingFor() {
        setDetail(SavedItemDetailUiState())

        compose.onNodeWithText("Loading note…").assertIsDisplayed()
        // No note yet, so there is nothing to send and nothing to delete.
        compose.onNodeWithText("Send to a notes app").assertDoesNotExist()
    }

    /** Delete is not reversible, so the dialog is the only way to reach the callback. */
    @Test
    fun deleteAsksBeforeItDeletes() {
        var deletes = 0
        compose.setRemnaContent { NoteItemDetailScreen(uiState = loaded, onDelete = { deletes++ }) }

        compose.onNodeWithText("Delete note and screenshot").performClick()
        assertEquals(0, deletes)

        compose.onNodeWithText("Delete note?").assertIsDisplayed()
        compose.onNodeWithText("Remnas will delete the saved note and its screenshot.").assertIsDisplayed()
        compose.onNodeWithText("Delete").performClick()

        assertEquals(1, deletes)
    }

    @Test
    fun bothActionsStayOnScreenOnANarrowPhone() {
        setDetail(loaded, size = Screen.Compact)

        compose.onNodeWithText("Send to a notes app").assertIsDisplayed()
        compose.onNodeWithText("Delete note and screenshot").assertIsDisplayed()
    }

    @Test
    fun bothActionsStayOnScreenAtTheLargeFontSize() {
        setDetail(loaded, size = Screen.Compact, fontScale = LARGE_FONT_SCALE)

        compose.onNodeWithText("Send to a notes app").assertIsDisplayed()
        compose.onNodeWithText("Delete note and screenshot").assertIsDisplayed()
    }

    private fun setDetail(uiState: SavedItemDetailUiState, size: DpSize = Screen.Default, fontScale: Float = 1f) =
        compose.setRemnaContent(size = size, fontScale = fontScale) { NoteItemDetailScreen(uiState = uiState) }
}
