package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.anki.AnkiAvailability
import com.dong.remna.core.domain.anki.AnkiDeck
import com.dong.remna.core.ui.anki.AnkiInstallDialog
import com.dong.remna.core.ui.anki.AnkiRefusal
import com.dong.remna.core.ui.anki.AnkiSend
import com.dong.remna.core.ui.anki.AnkiUiState
import com.dong.remna.core.ui.anki.SendToAnkiContent
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** "Send to Anki" on the screen of a saved word. New in step 2. One test per state of that action. */
class SendToAnkiTest {

    @get:Rule
    val compose = createComposeRule()

    private val english = AnkiDeck(id = 2, name = "English")
    private val ready = AnkiUiState(availability = AnkiAvailability.Ready, deck = english)

    @Test
    fun aWordInAnkiSaysSoAndHasNoButton() {
        setAction(ready.copy(send = AnkiSend.Sent))

        compose.onNodeWithText("In Anki").assertIsDisplayed()
        compose.onNodeWithText("Send to Anki").assertDoesNotExist()
        compose.onNodeWithText("Change").assertDoesNotExist()
    }

    @Test
    fun aReadyWordShowsTheButtonAndTheDeck() {
        setAction(ready)

        compose.onNodeWithText("Send to Anki").assertIsDisplayed()
        compose.onNodeWithText("Deck: English").assertIsDisplayed()
        compose.onNodeWithText("Change").assertIsDisplayed()
    }

    /** The first send. A tap opens the deck list, and there is no deck to name yet. */
    @Test
    fun withNoDeckThereIsNoDeckLine() {
        setAction(AnkiUiState(availability = AnkiAvailability.Ready))

        compose.onNodeWithText("Send to Anki").assertIsDisplayed()
        compose.onNodeWithText("Change").assertDoesNotExist()
    }

    @Test
    fun sendCallsBack() {
        var sends = 0
        compose.setRemnaContent { SendToAnkiContent(uiState = ready, onSendClick = { sends++ }) }

        compose.onNodeWithText("Send to Anki").performClick()

        assertEquals(1, sends)
    }

    /** The label makes room for the progress ring, and the deck cannot change under a running send. */
    @Test
    fun sendingHidesTheLabelAndTheDeckLine() {
        var sends = 0
        compose.setRemnaContent {
            SendToAnkiContent(uiState = ready.copy(send = AnkiSend.Sending), onSendClick = { sends++ })
        }

        compose.onNodeWithText("Send to Anki").assertDoesNotExist()
        compose.onNodeWithText("Change").assertDoesNotExist()
        assertEquals(0, sends)
    }

    /** Always drawn, unlike the switch of the review screen: this is where a user learns about Anki. */
    @Test
    fun withoutAnkiDroidTheButtonIsStillThere() {
        setAction(AnkiUiState(availability = AnkiAvailability.NotInstalled))

        compose.onNodeWithText("Send to Anki").assertIsDisplayed()
        compose.onNodeWithText("Change").assertDoesNotExist()
    }

    @Test
    fun theInstallDialogOffersToGetAnkiDroid() {
        var installs = 0
        var dismissals = 0
        compose.setRemnaContent { AnkiInstallDialog(onInstall = { installs++ }, onDismiss = { dismissals++ }) }

        compose.onNodeWithText("AnkiDroid is not installed").assertIsDisplayed()
        compose
            .onNodeWithText("Remnas sends words to AnkiDroid, the Anki app for Android. Install it, then come back.")
            .assertIsDisplayed()
        compose.onNodeWithText("Not now").performClick()
        compose.onNodeWithText("Get AnkiDroid").performClick()

        assertEquals(1, dismissals)
        assertEquals(1, installs)
    }

    /** AnkiDroid is installed, so an install button would be wrong. The text names the setting. */
    @Test
    fun theApiOffStateExplainsTheSetting() {
        setAction(AnkiUiState(availability = AnkiAvailability.ApiOff, deck = english))

        compose
            .onNodeWithText(
                "AnkiDroid does not accept cards from other apps. In AnkiDroid settings, turn on the AnkiDroid API.",
            )
            .assertIsDisplayed()
        compose.onNodeWithText("Send to Anki").assertIsDisplayed()
        compose.onNodeWithText("Open settings").assertDoesNotExist()
    }

    @Test
    fun aRefusedPermissionSaysWhyAndKeepsTheButton() {
        setAction(AnkiUiState(availability = AnkiAvailability.PermissionNeeded, refusal = AnkiRefusal.Refused))

        compose.onNodeWithText("Remnas needs your permission to add cards to AnkiDroid.").assertIsDisplayed()
        compose.onNodeWithText("Send to Anki").assertIsDisplayed()
    }

    @Test
    fun aBlockedPermissionOffersSettings() {
        var opened = 0
        compose.setRemnaContent {
            SendToAnkiContent(
                uiState = AnkiUiState(availability = AnkiAvailability.PermissionNeeded, refusal = AnkiRefusal.Blocked),
                onOpenSettings = { opened++ },
            )
        }

        compose.onNodeWithText("AnkiDroid access is turned off for Remnas. Turn it on in Settings.").assertIsDisplayed()
        compose.onNodeWithText("Open settings").performClick()

        assertEquals(1, opened)
    }

    @Test
    fun aFailedSendShowsTheReasonAndTheButtonAgain() {
        setAction(ready.copy(error = DomainError.AnkiWriteFailed))

        compose.onNodeWithText("AnkiDroid did not answer. Open AnkiDroid once, then try again.").assertIsDisplayed()
        compose.onNodeWithText("Send to Anki").assertIsDisplayed()
    }

    /**
     * The card is in Anki and the server could not be reached. The shared text for this failure
     * ends with "tap Retry", and this screen has no Retry button, so it has its own text.
     */
    @Test
    fun aSendThatCouldNotReachTheServerNamesNoRetryButton() {
        setAction(ready.copy(error = DomainError.Unreachable))

        compose.onNodeWithText(LINK_NOT_SAVED).assertIsDisplayed()
        compose.onNodeWithText("Retry", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Send to Anki").assertIsDisplayed()
    }

    @Test
    fun aSendWhileOfflineNamesNoRetryButton() {
        setAction(ready.copy(error = DomainError.Network))

        compose.onNodeWithText(LINK_NOT_SAVED).assertIsDisplayed()
        compose.onNodeWithText("Retry", substring = true).assertDoesNotExist()
    }

    @Test
    fun aDeckThatIsGoneAsksForAnother() {
        setAction(AnkiUiState(availability = AnkiAvailability.Ready, error = DomainError.AnkiDeckMissing))

        compose.onNodeWithText("That deck is no longer in AnkiDroid. Choose another deck.").assertIsDisplayed()
    }

    /** The backend's own sentence, for a word that another saved word already has in Anki. */
    @Test
    fun aNoteAnotherWordHasShowsTheServerText() {
        val message = "Anki already has this word from another saved word."
        setAction(
            ready.copy(error = DomainError.Api(status = 409, code = "ANKI_NOTE_ALREADY_LINKED", message = message)),
        )

        compose.onNodeWithText(message).assertIsDisplayed()
    }

    @Test
    fun theLongestStateFitsANarrowScreenWithLargeText() {
        setAction(
            AnkiUiState(availability = AnkiAvailability.PermissionNeeded, refusal = AnkiRefusal.Blocked),
            size = Screen.Compact,
            fontScale = LARGE_FONT_SCALE,
        )

        compose.onNodeWithText("Open settings").assertIsDisplayed()
        compose.onNodeWithText("Send to Anki").assertIsDisplayed()
    }

    private fun setAction(uiState: AnkiUiState, size: DpSize = Screen.Default, fontScale: Float = 1f) =
        compose.setRemnaContent(size = size, fontScale = fontScale) { SendToAnkiContent(uiState = uiState) }

    private companion object {
        const val LINK_NOT_SAVED = "The card is in Anki, but Remnas could not save that. " +
            "Check your connection, then send the word again."
    }
}
