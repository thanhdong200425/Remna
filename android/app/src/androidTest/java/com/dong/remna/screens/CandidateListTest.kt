package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.dong.remna.feature.draft.ui.CandidateList
import com.dong.remna.feature.draft.ui.CandidateRow
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The list of places, or of contacts, a draft found. New in step 3. */
class CandidateListTest {

    @get:Rule
    val compose = createComposeRule()

    private val rows = listOf(
        CandidateRow(title = "Sao Mai Noodles", subtitle = "13 Lo Duc"),
        CandidateRow(title = "Green Bowl", subtitle = "24 Le Van Huu"),
        CandidateRow(title = "27 Nguyen Trai Street", subtitle = null),
    )

    @Test
    fun everyCandidateIsListedUnderTheTitle() {
        compose.setRemnaContent {
            CandidateList(title = "Places in this screenshot", rows = rows, selected = 0, onChoose = {})
        }

        compose.onNodeWithText("Places in this screenshot").assertIsDisplayed()
        compose.onNodeWithText("Sao Mai Noodles", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("13 Lo Duc", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("27 Nguyen Trai Street", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun theChosenCandidateIsMarked() {
        compose.setRemnaContent { CandidateList(title = "Places", rows = rows, selected = 1, onChoose = {}) }

        compose.onNodeWithText("Green Bowl").assertIsSelected()
        compose.onNodeWithText("Sao Mai Noodles").assertIsNotSelected()
    }

    @Test
    fun tappingARowHandsBackItsIndex() {
        val chosen = mutableListOf<Int>()
        compose.setRemnaContent {
            CandidateList(title = "Places", rows = rows, selected = 0, onChoose = { chosen += it })
        }

        compose.onNodeWithText("27 Nguyen Trai Street").performClick()

        assertEquals(listOf(2), chosen)
    }

    /** An address can be long. It wraps, and the row under it is still on the screen. */
    @Test
    fun aLongAddressWrapsOnANarrowScreenWithLargeText() {
        val long = "Floor 3, 15 Hai Ba Trung Street, Ben Nghe Ward, District 1, Ho Chi Minh City"
        compose.setRemnaContent(size = Screen.Compact, fontScale = LARGE_FONT_SCALE) {
            CandidateList(
                title = "Places in this screenshot",
                rows = listOf(CandidateRow(title = "Harbor Logistics", subtitle = long)) + rows,
                selected = 0,
                onChoose = {},
            )
        }

        compose.onNodeWithText(long, useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Sao Mai Noodles", useUnmergedTree = true).assertIsDisplayed()
    }
}
