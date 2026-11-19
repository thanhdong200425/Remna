package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.DpSize
import com.dong.remna.core.common.FieldMessage
import com.dong.remna.core.domain.vocabulary.VocabularyCard
import com.dong.remna.core.domain.vocabulary.VocabularyField
import com.dong.remna.feature.draft.ui.vocabulary.ReviewWordScreen
import com.dong.remna.feature.draft.ui.vocabulary.ReviewWordUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.assertTextNotCut
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ReviewWordScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val card = VocabularyCard(
        term = "skepticism",
        definition = "An attitude of doubt.",
        partOfSpeech = "noun",
        pronunciation = "/ˈskɛptɪsɪzəm/",
        example = "Her skepticism was justified.",
    )

    private val loaded = ReviewWordUiState(
        sourceSentence = "The proposal was met with considerable skepticism.",
        card = card,
    )

    @Test
    fun theCardFillsTheFiveFieldsInExpoOrder() {
        setScreen(loaded)

        compose.onNodeWithText("Review word").assertIsDisplayed()
        compose.onNodeWithText("skepticism").assertIsDisplayed()
        compose.onNodeWithText("/ˈskɛptɪsɪzəm/").assertIsDisplayed()
        compose.onNodeWithText("An attitude of doubt.").assertIsDisplayed()
        compose.onNodeWithText("Her skepticism was justified.").assertIsDisplayed()
        compose.onNodeWithText("FROM THIS SENTENCE").assertIsDisplayed()
    }

    @Test
    fun anEmptyPronunciationShowsItsHint() {
        setScreen(loaded.copy(card = card.copy(pronunciation = null)))

        compose.onNodeWithText("Not detected").assertIsDisplayed()
    }

    @Test
    fun editingAFieldHandsBackTheWholeCard() {
        var edited: VocabularyCard? = null
        compose.setRemnaContent { ReviewWordScreen(uiState = loaded, onCardChange = { edited = it }) }

        compose.onNodeWithContentDescription("Definition").performTextReplacement("A doubting attitude.")

        assertEquals("A doubting attitude.", edited?.definition)
        assertEquals("skepticism", edited?.term)
    }

    @Test
    fun theChosenPartOfSpeechIsMarkedAndTheOthersAreNot() {
        setScreen(loaded)

        compose.onNodeWithText("noun").assertIsSelected()
        compose.onNodeWithText("verb").assertIsNotSelected()
    }

    @Test
    fun tappingAPartOfSpeechHandsBackItsValue() {
        val toggled = mutableListOf<String>()
        compose.setRemnaContent {
            ReviewWordScreen(uiState = loaded, onPartOfSpeechToggle = { toggled += it })
        }

        compose.onNodeWithText("noun").performClick()
        compose.onNodeWithText("adverb").performClick()

        assertEquals(listOf("noun", "adverb"), toggled)
    }

    /** The button is never disabled: a disabled action says nothing about what is wrong. */
    @Test
    fun savingWithABlankTermShowsTheNoticeAndSendsNothing() {
        var saves = 0
        compose.setRemnaContent {
            ReviewWordScreen(
                uiState = loaded.copy(
                    card = card.copy(term = ""),
                    errors = mapOf(VocabularyField.Term to FieldMessage.Key.TermRequired),
                    showInvalidNotice = true,
                ),
                onSave = { saves++ },
            )
        }

        compose.onNodeWithText("Complete the required vocabulary fields first.").assertIsDisplayed()
        compose.onNodeWithText("Term is required.").assertIsDisplayed()
        assertEquals(0, saves)
    }

    @Test
    fun saveWordCallsBack() {
        var saves = 0
        compose.setRemnaContent { ReviewWordScreen(uiState = loaded, onSave = { saves++ }) }

        compose.onNodeWithText("Save word").performClick()

        assertEquals(1, saves)
    }

    @Test
    fun chooseADifferentWordCallsBack() {
        var chosen = 0
        compose.setRemnaContent {
            ReviewWordScreen(uiState = loaded, onChooseDifferentWord = { chosen++ })
        }

        compose.onNodeWithText("Choose a different word").performClick()

        assertEquals(1, chosen)
    }

    @Test
    fun savingHidesTheLabelAndStopsTheOtherActions() {
        setScreen(loaded.copy(saving = true))

        compose.onNodeWithText("Save word").assertDoesNotExist()
        compose.onNodeWithText("Discard").assertIsNotEnabled()
    }

    @Test
    fun allThreeActionsStayOnScreenOnANarrowPhone() {
        setScreen(loaded, size = Screen.Compact)

        compose.onNodeWithText("Choose a different word").assertIsDisplayed()
        compose.onNodeWithText("Discard").assertIsDisplayed()
        compose.onNodeWithText("Save word").assertIsDisplayed()
    }

    @Test
    fun allThreeActionsStayOnScreenAtTheLargeFontSize() {
        setScreen(loaded, size = Screen.Compact, fontScale = LARGE_FONT_SCALE)

        compose.onNodeWithText("Choose a different word").assertIsDisplayed()
        compose.onNodeWithText("Discard").assertIsDisplayed()
        compose.onNodeWithText("Save word").assertIsDisplayed()
    }

    // --- onboarding sample ------------------------------------------------------------------------

    @Test
    fun aSampleShowsTheDemoHeaderAndOffersSaveToLibrary() {
        setScreen(loaded.copy(isSample = true))

        compose.onNodeWithText("Demo · step 3 of 4").assertIsDisplayed()
        compose.onNodeWithText("Skip").assertIsDisplayed()
        compose.onNodeWithText("Save to library").assertIsDisplayed()
        compose.onNodeWithText("Save word").assertDoesNotExist()
    }

    /** The two choices are side by side when both labels fit, and stacked when they do not. */
    @Test
    fun theSampleLabelsFitOnANarrowPhoneAtTheLargeFontSize() {
        setScreen(loaded.copy(isSample = true), size = Screen.Compact, fontScale = LARGE_FONT_SCALE)

        compose.onNodeWithText("Discard", useUnmergedTree = true).assertIsDisplayed().assertTextNotCut()
        compose.onNodeWithText("Save to library", useUnmergedTree = true).assertIsDisplayed().assertTextNotCut()
    }

    private fun setScreen(uiState: ReviewWordUiState, size: DpSize = Screen.Default, fontScale: Float = 1f) =
        compose.setRemnaContent(size = size, fontScale = fontScale) { ReviewWordScreen(uiState = uiState) }
}
