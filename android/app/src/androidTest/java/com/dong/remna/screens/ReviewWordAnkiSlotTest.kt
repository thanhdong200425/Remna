package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.DpSize
import com.dong.remna.core.domain.anki.AnkiAvailability
import com.dong.remna.core.domain.anki.AnkiDeck
import com.dong.remna.core.domain.vocabulary.VocabularyCard
import com.dong.remna.core.ui.anki.AnkiOptionContent
import com.dong.remna.core.ui.anki.AnkiUiState
import com.dong.remna.feature.draft.ui.vocabulary.ReviewWordScreen
import com.dong.remna.feature.draft.ui.vocabulary.ReviewWordUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * The Anki row inside the word review screen. New in step 2.
 *
 * In its own file and not in `ReviewWordScreenTest`, because other work edits that file at the same
 * time.
 */
class ReviewWordAnkiSlotTest {

    @get:Rule
    val compose = createComposeRule()

    private val loaded = ReviewWordUiState(
        sourceSentence = "The proposal was met with considerable skepticism.",
        card = VocabularyCard(
            term = "skepticism",
            definition = "An attitude of doubt.",
            partOfSpeech = "noun",
            pronunciation = "/ˈskɛptɪsɪzəm/",
            example = "Her skepticism was justified.",
        ),
    )

    private val anki = AnkiUiState(
        availability = AnkiAvailability.Ready,
        saveToAnki = true,
        deck = AnkiDeck(id = 2, name = "English"),
    )

    /** In the scroll area, after the card: the user reads the word first, then decides where it goes. */
    @Test
    fun theAnkiOptionIsDrawnAfterTheCard() {
        setScreen()

        val example = compose.onNodeWithText("Her skepticism was justified.").fetchSemanticsNode().boundsInRoot
        val option = compose.onNodeWithText("Also save to Anki").fetchSemanticsNode().boundsInRoot
        assertTrue(example.bottom <= option.top)
        compose.onNodeWithText("Deck: English").performScrollTo().assertIsDisplayed()
    }

    /**
     * On a phone of the usual size the switch is on screen when the review opens. A row the user
     * must scroll to would be a row most users never see.
     */
    @Test
    fun theSwitchIsOnScreenWithoutAScrollOnAPixelSizedPhone() {
        setScreen()

        compose.onNodeWithText("Also save to Anki").assertIsDisplayed()
    }

    /** The row must not push the three actions off the screen. It scrolls; they do not. */
    @Test
    fun allThreeActionsStayOnScreenWithTheOptionOnANarrowPhone() {
        setScreen(size = Screen.Compact)

        compose.onNodeWithText("Choose a different word").assertIsDisplayed()
        compose.onNodeWithText("Discard").assertIsDisplayed()
        compose.onNodeWithText("Save word").assertIsDisplayed()
    }

    @Test
    fun allThreeActionsStayOnScreenWithTheOptionAtTheLargeFontSize() {
        setScreen(size = Screen.Compact, fontScale = LARGE_FONT_SCALE)

        compose.onNodeWithText("Choose a different word").assertIsDisplayed()
        compose.onNodeWithText("Discard").assertIsDisplayed()
        compose.onNodeWithText("Save word").assertIsDisplayed()
        compose.onNodeWithText("Also save to Anki").performScrollTo().assertIsDisplayed()
    }

    /** A sample word is made-up content. The demo must not offer Anki or ask for its permission. */
    @Test
    fun theOnboardingDemoHasNoAnkiOption() {
        compose.setRemnaContent {
            ReviewWordScreen(uiState = loaded.copy(isSample = true), ankiOption = { AnkiOptionContent(uiState = anki) })
        }

        compose.onNodeWithText("Also save to Anki").assertDoesNotExist()
        compose.onNodeWithText("Deck: English").assertDoesNotExist()
    }

    /** With no slot the screen is the same as before step 2. */
    @Test
    fun withoutTheSlotThereIsNoAnkiText() {
        compose.setRemnaContent { ReviewWordScreen(uiState = loaded) }

        compose.onNodeWithText("Also save to Anki").assertDoesNotExist()
    }

    private fun setScreen(size: DpSize = Screen.Default, fontScale: Float = 1f) =
        compose.setRemnaContent(size = size, fontScale = fontScale) {
            ReviewWordScreen(uiState = loaded, ankiOption = { AnkiOptionContent(uiState = anki) })
        }
}
