package com.dong.remna.screens

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.DpSize
import com.dong.remna.core.common.FieldMessage
import com.dong.remna.core.domain.note.NoteDraft
import com.dong.remna.core.domain.note.NoteField
import com.dong.remna.feature.draft.ui.note.ReviewNoteScreen
import com.dong.remna.feature.draft.ui.note.ReviewNoteUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.assertTextNotCut
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The review screen of a note draft. New in step 5. */
class ReviewNoteScreenTest {

    @get:Rule
    val compose = createComposeRule()

    // Invented values. The domains are example.com and example.org.
    private val oats = NoteDraft(
        title = "Overnight oats",
        text = "½ cup rolled oats\nMix, then chill overnight.",
        links = listOf("https://example.com/overnight-oats", "https://example.org/chia"),
    )

    private val loaded = ReviewNoteUiState(draft = oats)

    @Test
    fun theNoteFillsItsFields() {
        setScreen(loaded)

        compose.onNodeWithText("Review note").assertIsDisplayed()
        compose.onNodeWithText("Overnight oats").assertIsDisplayed()
        compose.onNodeWithText("½ cup rolled oats\nMix, then chill overnight.").assertIsDisplayed()
        compose.onNodeWithText("https://example.com/overnight-oats").assertIsDisplayed()
        compose.onNodeWithText("https://example.org/chia").assertIsDisplayed()
    }

    /** One field for each link the AI found, and no "add" button. */
    @Test
    fun eachLinkHasItsOwnField() {
        setScreen(loaded)

        compose.onAllNodesWithContentDescription("Link").assertCountEquals(2)
    }

    /** The user can add a link that the AI did not find. */
    @Test
    fun aNoteWithNoLinkHasOneEmptyLinkField() {
        var edited: NoteDraft? = null
        compose.setRemnaContent {
            ReviewNoteScreen(uiState = ReviewNoteUiState(draft = oats.copy(links = emptyList())), onDraftChange = {
                edited =
                    it
            })
        }

        compose.onAllNodesWithContentDescription("Link").assertCountEquals(1)
        compose.onNodeWithContentDescription("Link").performTextReplacement("example.com/a")

        assertEquals(oats.copy(links = listOf("example.com/a")), edited)
    }

    @Test
    fun editingTheTextHandsBackTheWholeNote() {
        var edited: NoteDraft? = null
        compose.setRemnaContent { ReviewNoteScreen(uiState = loaded, onDraftChange = { edited = it }) }

        compose.onNodeWithContentDescription("Text").performTextReplacement("1 cup oats")

        assertEquals(oats.copy(text = "1 cup oats"), edited)
    }

    /** The row numbers must not move while the user types, so an emptied link stays as a row. */
    @Test
    fun anEmptiedLinkStaysInItsRow() {
        var edited: NoteDraft? = null
        compose.setRemnaContent { ReviewNoteScreen(uiState = loaded, onDraftChange = { edited = it }) }

        compose.onAllNodesWithContentDescription("Link")[0].performTextReplacement("")

        assertEquals(oats.copy(links = listOf("", "https://example.org/chia")), edited)
    }

    /** The server stores nothing for an empty title, and not an empty text. */
    @Test
    fun anEmptiedTitleIsHandedBackAsNoValue() {
        var edited: NoteDraft? = null
        compose.setRemnaContent { ReviewNoteScreen(uiState = loaded, onDraftChange = { edited = it }) }

        compose.onNodeWithContentDescription("Title").performTextReplacement("")

        assertEquals(oats.copy(title = null), edited)
    }

    /** The button is never disabled: a disabled action says nothing about what is wrong. */
    @Test
    fun savingWithAWrongLinkShowsTheNoticeAndTheErrorOnThatRow() {
        var saves = 0
        compose.setRemnaContent {
            ReviewNoteScreen(
                uiState = ReviewNoteUiState(
                    draft = oats.copy(links = listOf("https://example.com/overnight-oats", "javascript:alert(1)")),
                    errors = mapOf(NoteField.Link(1) to FieldMessage.Key.NotALink),
                    showInvalidNotice = true,
                ),
                onSave = { saves++ },
            )
        }

        compose.onNodeWithText("This is not a web link.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Add text or a link, and check each link.").performScrollTo().assertIsDisplayed()
        assertEquals(0, saves)
    }

    @Test
    fun saveNoteCallsBack() {
        var saves = 0
        compose.setRemnaContent { ReviewNoteScreen(uiState = loaded, onSave = { saves++ }) }

        compose.onNodeWithText("Save note").performClick()

        assertEquals(1, saves)
    }

    @Test
    fun savingHidesTheLabelAndStopsDiscard() {
        setScreen(loaded.copy(saving = true))

        compose.onNodeWithText("Save note").assertDoesNotExist()
        compose.onNodeWithText("Discard").assertIsNotEnabled()
    }

    /** A note has one card, so there is no list of other notes to choose from. */
    @Test
    fun thereIsNoChoiceOfAnotherNote() {
        setScreen(loaded)

        compose.onNodeWithText("Choose a different note").assertDoesNotExist()
    }

    /** A long text makes the form scroll. The two actions stay at the bottom of the screen. */
    @Test
    fun bothActionsStayOnScreenWithALongTextOnANarrowPhone() {
        setScreen(
            ReviewNoteUiState(draft = oats.copy(text = "A line of the note.\n".repeat(200))),
            size = Screen.Compact,
        )

        compose.onNodeWithText("Discard").assertIsDisplayed()
        compose.onNodeWithText("Save note").assertIsDisplayed()
    }

    @Test
    fun bothActionsStayOnScreenAtTheLargeFontSize() {
        setScreen(loaded, size = Screen.Compact, fontScale = LARGE_FONT_SCALE)

        compose.onNodeWithText("Discard").assertIsDisplayed()
        compose.onNodeWithText("Save note").assertIsDisplayed()
    }

    @Test
    fun theSaveLabelIsNotCutAtTheLargeFontSize() {
        setScreen(loaded, size = Screen.Compact, fontScale = LARGE_FONT_SCALE)

        compose.onNodeWithText("Save note", useUnmergedTree = true).assertTextNotCut()
    }

    // --- onboarding sample ------------------------------------------------------------------------
    // No sample is a note. This is a sample that the AI reads as a note.

    @Test
    fun aSampleShowsTheDemoHeaderAndOffersSaveToLibrary() {
        setScreen(loaded.copy(isSample = true))

        compose.onNodeWithText("Demo · step 2 of 3").assertIsDisplayed()
        compose.onNodeWithText("Skip").assertIsDisplayed()
        compose.onNodeWithText("Save to library").assertIsDisplayed()
        compose.onNodeWithText("Save note").assertDoesNotExist()
    }

    private fun setScreen(uiState: ReviewNoteUiState, size: DpSize = Screen.Default, fontScale: Float = 1f) =
        compose.setRemnaContent(size = size, fontScale = fontScale) { ReviewNoteScreen(uiState = uiState) }
}
