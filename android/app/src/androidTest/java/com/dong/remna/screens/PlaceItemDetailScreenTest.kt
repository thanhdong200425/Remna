@file:OptIn(ExperimentalTime::class)

package com.dong.remna.screens

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.handoff.HandOff
import com.dong.remna.feature.library.ui.SavedItemPreviews
import com.dong.remna.feature.library.ui.detail.PlaceItemDetailScreen
import com.dong.remna.feature.library.ui.detail.SavedItemDetailUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import kotlin.time.ExperimentalTime

/** The screen of a saved place. New in step 3. */
class PlaceItemDetailScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val place = SavedItemPreviews.place
    private val loaded = SavedItemDetailUiState(item = place, loading = false)

    @Test
    fun everyFieldOfTheSavedPlaceIsOnScreen() {
        setDetail(loaded)

        compose.onNodeWithText("Saved place").assertIsDisplayed()
        compose.onNodeWithText("PLACE").assertIsDisplayed()
        compose.onNodeWithText("Cafe Lumen").assertIsDisplayed()
        compose.onNodeWithText("12 Hang Bac, Hoan Kiem, Hanoi").assertIsDisplayed()
        compose.onNodeWithText("The best egg coffee in the Old Quarter.").assertIsDisplayed()
        compose.onNodeWithText("Open in Maps").assertIsDisplayed()
    }

    /** `RemnaIconRow` draws nothing for a null value, and a card with no row is not drawn. */
    @Test
    fun aPlaceWithOnlyANameShowsNoEmptyRow() {
        setDetail(SavedItemDetailUiState(item = place.copy(address = null, note = null), loading = false))

        compose.onNodeWithText("Cafe Lumen").assertIsDisplayed()
        compose.onNodeWithText("12 Hang Bac, Hoan Kiem, Hanoi").assertDoesNotExist()
        compose.onNodeWithText("Open in Maps").assertIsDisplayed()
    }

    /** "Meet me at 12 Hang Bac": the address is the title, and it is on the screen one time. */
    @Test
    fun aPlaceWithNoNameHasItsAddressAsTheTitle() {
        setDetail(SavedItemDetailUiState(item = place.copy(name = null), loading = false))

        compose.onAllNodesWithText("12 Hang Bac, Hoan Kiem, Hanoi").assertCountEquals(1)
    }

    @Test
    fun openInMapsHandsBackASearchForTheNameAndTheAddress() {
        val handOffs = mutableListOf<HandOff>()
        compose.setRemnaContent { PlaceItemDetailScreen(uiState = loaded, onHandOff = { handOffs += it }) }

        compose.onNodeWithText("Open in Maps").performClick()

        assertEquals(
            listOf<HandOff>(HandOff.MapSearch(query = "Cafe Lumen, 12 Hang Bac, Hoan Kiem, Hanoi")),
            handOffs,
        )
    }

    /** A phone with no map app and no browser. The place stays on the screen. */
    @Test
    fun theNoAppMessageShowsUnderThePlace() {
        setDetail(loaded.copy(error = DomainError.NoAppForHandOff))

        compose.onNodeWithText("No app on this phone can open this.").assertIsDisplayed()
        compose.onNodeWithText("Cafe Lumen").assertIsDisplayed()
    }

    @Test
    fun theLoadingShellSaysWhatItIsWaitingFor() {
        setDetail(SavedItemDetailUiState())

        compose.onNodeWithText("Loading place…").assertIsDisplayed()
        // No place yet, so there is nothing to open and nothing to delete.
        compose.onNodeWithText("Open in Maps").assertDoesNotExist()
    }

    /** Delete is not reversible, so the dialog is the only way to reach the callback. */
    @Test
    fun deleteAsksBeforeItDeletes() {
        var deletes = 0
        compose.setRemnaContent { PlaceItemDetailScreen(uiState = loaded, onDelete = { deletes++ }) }

        compose.onNodeWithText("Delete place and screenshot").performClick()
        assertEquals(0, deletes)

        compose.onNodeWithText("Delete place?").assertIsDisplayed()
        compose.onNodeWithText("Remnas will delete the saved place and its screenshot.").assertIsDisplayed()
        compose.onNodeWithText("Delete").performClick()

        assertEquals(1, deletes)
    }

    @Test
    fun bothActionsStayOnScreenOnANarrowPhone() {
        setDetail(loaded, size = Screen.Compact)

        compose.onNodeWithText("Open in Maps").assertIsDisplayed()
        compose.onNodeWithText("Delete place and screenshot").assertIsDisplayed()
    }

    @Test
    fun bothActionsStayOnScreenAtTheLargeFontSize() {
        setDetail(loaded, size = Screen.Compact, fontScale = LARGE_FONT_SCALE)

        compose.onNodeWithText("Open in Maps").assertIsDisplayed()
        compose.onNodeWithText("Delete place and screenshot").assertIsDisplayed()
    }

    private fun setDetail(uiState: SavedItemDetailUiState, size: DpSize = Screen.Default, fontScale: Float = 1f) =
        compose.setRemnaContent(size = size, fontScale = fontScale) { PlaceItemDetailScreen(uiState = uiState) }
}
