package com.dong.remna.screens

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.feature.draft.ui.switchkind.SwitchKindScreen
import com.dong.remna.feature.draft.ui.switchkind.SwitchKindUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SwitchKindScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theTitleSaysWhichKindIsBeingLookedFor() {
        setScreen(SwitchKindUiState(target = AnalysisKind.Vocabulary, switching = true))

        compose.onNodeWithText("Looking for a word").assertIsDisplayed()
    }

    @Test
    fun theTitleForAnEvent() {
        setScreen(SwitchKindUiState(target = AnalysisKind.Calendar, switching = true))

        compose.onNodeWithText("Looking for an event").assertIsDisplayed()
    }

    @Test
    fun theTitleForAPlace() {
        setScreen(SwitchKindUiState(target = AnalysisKind.Place, switching = true))

        compose.onNodeWithText("Looking for a place").assertIsDisplayed()
    }

    @Test
    fun theTitleForANote() {
        setScreen(SwitchKindUiState(target = AnalysisKind.Note, switching = true))

        compose.onNodeWithText("Looking for a note").assertIsDisplayed()
    }

    @Test
    fun theTitleForAContact() {
        setScreen(SwitchKindUiState(target = AnalysisKind.Contact, switching = true))

        compose.onNodeWithText("Looking for a contact").assertIsDisplayed()
    }

    /** While the model reads the screenshot there is nothing to choose, so there are no buttons. */
    @Test
    fun noButtonsWhileTheSwitchRuns() {
        setScreen(SwitchKindUiState(target = AnalysisKind.Vocabulary, switching = true))

        compose.onAllNodesWithText("Retry").assertCountEquals(0)
        compose.onAllNodesWithText("Discard").assertCountEquals(0)
    }

    @Test
    fun aFailureShowsItsMessageAndBothWaysOut() {
        var retried = false
        var discardAsked = false
        compose.setRemnaContent {
            SwitchKindScreen(
                uiState = SwitchKindUiState(target = AnalysisKind.Vocabulary, error = DomainError.Network),
                onRetry = { retried = true },
                onDiscardRequest = { discardAsked = true },
            )
        }

        // The shared message names the button, so the two texts must use the same word.
        compose.onNodeWithText("You are offline. Turn on Wi-Fi or mobile data, then tap Retry.").assertIsDisplayed()
        compose.onNodeWithText("Retry").assertIsDisplayed().performClick()
        assertTrue(retried)
        compose.onNodeWithText("Discard").assertIsDisplayed().performClick()
        assertTrue(discardAsked)
    }

    @Test
    fun discardAsksFirst() {
        var confirmed = false
        compose.setRemnaContent {
            SwitchKindScreen(
                uiState = SwitchKindUiState(
                    target = AnalysisKind.Vocabulary,
                    error = DomainError.Network,
                    showDiscardDialog = true,
                ),
                onDiscardConfirm = { confirmed = true },
            )
        }

        compose.onNodeWithText("Discard this draft?").assertIsDisplayed()
        compose.onNodeWithText("Keep my draft").assertIsDisplayed()
        // Two "Discard" texts now: the button under the dialog and the dialog's own answer.
        compose.onAllNodesWithText("Discard")[1].performClick()
        assertTrue(confirmed)
    }

    @Test
    fun theFailureStateFitsANarrowScreenWithLargeText() {
        setScreen(
            SwitchKindUiState(target = AnalysisKind.Calendar, error = DomainError.Network),
            size = Screen.Compact,
            fontScale = LARGE_FONT_SCALE,
        )

        compose.onNodeWithText("Looking for an event").assertIsDisplayed()
        compose.onNodeWithText("Retry").assertIsDisplayed()
        compose.onNodeWithText("Discard").assertIsDisplayed()
    }

    private fun setScreen(uiState: SwitchKindUiState, size: DpSize = Screen.Default, fontScale: Float = 1f) =
        compose.setRemnaContent(size = size, fontScale = fontScale) { SwitchKindScreen(uiState = uiState) }
}
