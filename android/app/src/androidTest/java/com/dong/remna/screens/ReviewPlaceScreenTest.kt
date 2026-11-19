package com.dong.remna.screens

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.DpSize
import com.dong.remna.core.common.FieldMessage
import com.dong.remna.core.domain.place.PlaceCard
import com.dong.remna.core.domain.place.PlaceDraft
import com.dong.remna.core.domain.place.PlaceField
import com.dong.remna.feature.draft.ui.place.ReviewPlaceScreen
import com.dong.remna.feature.draft.ui.place.ReviewPlaceUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.assertTextNotCut
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The review screen of a place draft. New in step 3. */
class ReviewPlaceScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val lumen = PlaceCard(name = "Cafe Lumen", address = "12 Hang Bac, Hanoi", note = "Egg coffee")
    private val giang = PlaceCard(name = "Giang Cafe", address = "39 Nguyen Huu Huan")

    private val loaded = ReviewPlaceUiState(draft = PlaceDraft(candidates = listOf(lumen, giang)))
    private val onePlace = ReviewPlaceUiState(draft = PlaceDraft(candidates = listOf(lumen)))

    @Test
    fun theFirstCandidateFillsTheThreeFields() {
        setScreen(loaded)

        compose.onNodeWithText("Review place").assertIsDisplayed()
        compose.onNodeWithText("Cafe Lumen").assertIsDisplayed()
        compose.onNodeWithText("12 Hang Bac, Hanoi").assertIsDisplayed()
        compose.onNodeWithText("Egg coffee").assertIsDisplayed()
    }

    @Test
    fun editingAFieldHandsBackTheWholeCard() {
        var edited: PlaceCard? = null
        compose.setRemnaContent { ReviewPlaceScreen(uiState = loaded, onCardChange = { edited = it }) }

        compose.onNodeWithContentDescription("Note").performTextReplacement("Go early")

        assertEquals(lumen.copy(note = "Go early"), edited)
    }

    /** The server stores nothing for an empty field, and not an empty text. */
    @Test
    fun anEmptiedFieldIsHandedBackAsNoValue() {
        var edited: PlaceCard? = null
        compose.setRemnaContent { ReviewPlaceScreen(uiState = loaded, onCardChange = { edited = it }) }

        compose.onNodeWithContentDescription("Address").performTextReplacement("")

        assertEquals(lumen.copy(address = null), edited)
    }

    @Test
    fun theChoiceLinkShowsOnlyWithTwoCandidates() {
        setScreen(onePlace)
        compose.onAllNodesWithText("Choose a different place").assertCountEquals(0)
    }

    @Test
    fun chooseADifferentPlaceCallsBack() {
        var opened = 0
        compose.setRemnaContent { ReviewPlaceScreen(uiState = loaded, onChooseClick = { opened++ }) }

        compose.onNodeWithText("Choose a different place").performClick()

        assertEquals(1, opened)
    }

    @Test
    fun theOpenListShowsEveryPlaceAndHandsBackTheChosenOne() {
        val chosen = mutableListOf<Int>()
        compose.setRemnaContent {
            ReviewPlaceScreen(uiState = loaded.copy(showChoices = true), onCandidatePicked = { chosen += it })
        }

        compose.onNodeWithText("Places in this screenshot").assertIsDisplayed()
        // "Cafe Lumen" is on the screen two times: in its field, and in the list.
        compose.onAllNodesWithText("Cafe Lumen").assertCountEquals(2)
        compose.onNodeWithText("Giang Cafe").assertIsDisplayed().performClick()

        assertEquals(listOf(1), chosen)
    }

    @Test
    fun thePlaceOnTheScreenIsMarkedInTheList() {
        setScreen(ReviewPlaceUiState(draft = loaded.draft?.select(1), showChoices = true))

        compose.onAllNodesWithText("Giang Cafe")[1].assertIsSelected()
    }

    /** The button is never disabled: a disabled action says nothing about what is wrong. */
    @Test
    fun savingWithNoNameAndNoAddressShowsTheNoticeAndTheFieldError() {
        var saves = 0
        compose.setRemnaContent {
            ReviewPlaceScreen(
                uiState = ReviewPlaceUiState(
                    draft = PlaceDraft(candidates = listOf(PlaceCard(note = "Egg coffee"))),
                    errors = mapOf(PlaceField.Name to FieldMessage.Key.NameOrAddressRequired),
                    showInvalidNotice = true,
                ),
                onSave = { saves++ },
            )
        }

        compose.onNodeWithText("Add a name or an address first.").assertIsDisplayed()
        compose.onNodeWithText("Add a name or an address.").assertIsDisplayed()
        assertEquals(0, saves)
    }

    @Test
    fun savePlaceCallsBack() {
        var saves = 0
        compose.setRemnaContent { ReviewPlaceScreen(uiState = loaded, onSave = { saves++ }) }

        compose.onNodeWithText("Save place").performClick()

        assertEquals(1, saves)
    }

    @Test
    fun savingHidesTheLabelAndStopsTheOtherActions() {
        setScreen(loaded.copy(saving = true))

        compose.onNodeWithText("Save place").assertDoesNotExist()
        compose.onNodeWithText("Discard").assertIsNotEnabled()
        compose.onNodeWithText("Choose a different place").assertIsNotEnabled()
    }

    @Test
    fun allThreeActionsStayOnScreenOnANarrowPhone() {
        setScreen(loaded, size = Screen.Compact)

        compose.onNodeWithText("Choose a different place").assertIsDisplayed()
        compose.onNodeWithText("Discard").assertIsDisplayed()
        compose.onNodeWithText("Save place").assertIsDisplayed()
    }

    @Test
    fun allThreeActionsStayOnScreenAtTheLargeFontSize() {
        setScreen(loaded, size = Screen.Compact, fontScale = LARGE_FONT_SCALE)

        compose.onNodeWithText("Choose a different place").assertIsDisplayed()
        compose.onNodeWithText("Discard").assertIsDisplayed()
        compose.onNodeWithText("Save place").assertIsDisplayed()
    }

    @Test
    fun theSaveLabelIsNotCutAtTheLargeFontSize() {
        setScreen(loaded, size = Screen.Compact, fontScale = LARGE_FONT_SCALE)

        compose.onNodeWithText("Save place", useUnmergedTree = true).assertTextNotCut()
    }

    // --- onboarding sample ------------------------------------------------------------------------
    // No sample is a place. This is a sample that the AI reads as a place.

    @Test
    fun aSampleShowsTheDemoHeaderAndOffersSaveToLibrary() {
        setScreen(loaded.copy(isSample = true))

        compose.onNodeWithText("Demo · step 2 of 3").assertIsDisplayed()
        compose.onNodeWithText("Skip").assertIsDisplayed()
        compose.onNodeWithText("Save to library").assertIsDisplayed()
        compose.onNodeWithText("Save place").assertDoesNotExist()
    }

    private fun setScreen(uiState: ReviewPlaceUiState, size: DpSize = Screen.Default, fontScale: Float = 1f) =
        compose.setRemnaContent(size = size, fontScale = fontScale) { ReviewPlaceScreen(uiState = uiState) }
}
