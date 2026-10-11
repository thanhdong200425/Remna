package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.anki.AnkiAvailability
import com.dong.remna.core.domain.anki.AnkiDeck
import com.dong.remna.core.ui.anki.AnkiOptionContent
import com.dong.remna.core.ui.anki.AnkiRefusal
import com.dong.remna.core.ui.anki.AnkiUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** "Also save to Anki" on the word review screen. New in step 2. */
class AnkiOptionTest {

    @get:Rule
    val compose = createComposeRule()

    private val english = AnkiDeck(id = 2, name = "English")
    private val ready = AnkiUiState(availability = AnkiAvailability.Ready, deck = english)

    /** A user with no AnkiDroid sees no Anki text on the review screen. The word screen explains it. */
    @Test
    fun theRowIsNotDrawnWithoutAnkiDroid() {
        setOption(AnkiUiState(availability = AnkiAvailability.NotInstalled, saveToAnki = true, deck = english))

        compose.onNodeWithText("Also save to Anki").assertDoesNotExist()
    }

    @Test
    fun theRowIsNotDrawnWhenTheApiIsOff() {
        setOption(AnkiUiState(availability = AnkiAvailability.ApiOff))

        compose.onNodeWithText("Also save to Anki").assertDoesNotExist()
        compose.onNodeWithText("AnkiDroid does not accept cards", substring = true).assertDoesNotExist()
    }

    @Test
    fun theSwitchIsOffBeforeThePermissionIsGiven() {
        setOption(AnkiUiState(availability = AnkiAvailability.PermissionNeeded, saveToAnki = true))

        compose.onNodeWithText("Also save to Anki").assertIsDisplayed().assertIsOff()
        compose.onNodeWithText("Change").assertDoesNotExist()
    }

    @Test
    fun theSwitchShowsTheDeckName() {
        setOption(ready.copy(saveToAnki = true))

        compose.onNodeWithText("Also save to Anki").assertIsOn()
        compose.onNodeWithText("Deck: English").assertIsDisplayed()
        compose.onNodeWithText("Change").assertIsDisplayed()
    }

    /** The deck stays on screen with the switch off, so the user sees where a word would go. */
    @Test
    fun aRememberedDeckShowsWithTheSwitchOff() {
        setOption(ready)

        compose.onNodeWithText("Also save to Anki").assertIsOff()
        compose.onNodeWithText("Deck: English").assertIsDisplayed()
    }

    @Test
    fun tappingTheRowHandsBackTheNewValue() {
        val changes = mutableListOf<Boolean>()
        compose.setRemnaContent { AnkiOptionContent(uiState = ready, onSwitchChange = { changes += it }) }

        compose.onNodeWithText("Also save to Anki").performClick()

        assertEquals(listOf(true), changes)
    }

    @Test
    fun changeCallsBackAndDoesNotMoveTheSwitch() {
        val changes = mutableListOf<Boolean>()
        var deckClicks = 0
        compose.setRemnaContent {
            AnkiOptionContent(uiState = ready, onSwitchChange = { changes += it }, onDeckClick = { deckClicks++ })
        }

        compose.onNodeWithText("Change").performClick()

        assertEquals(1, deckClicks)
        assertEquals(emptyList<Boolean>(), changes)
    }

    @Test
    fun aRefusedPermissionSaysWhy() {
        setOption(AnkiUiState(availability = AnkiAvailability.PermissionNeeded, refusal = AnkiRefusal.Refused))

        compose.onNodeWithText("Remnas needs your permission to add cards to AnkiDroid.").assertIsDisplayed()
        compose.onNodeWithText("Open settings").assertDoesNotExist()
    }

    @Test
    fun aBlockedPermissionOffersSettings() {
        var opened = 0
        compose.setRemnaContent {
            AnkiOptionContent(
                uiState = AnkiUiState(availability = AnkiAvailability.PermissionNeeded, refusal = AnkiRefusal.Blocked),
                onOpenSettings = { opened++ },
            )
        }

        compose.onNodeWithText("AnkiDroid access is turned off for Remnas. Turn it on in Settings.").assertIsDisplayed()
        compose.onNodeWithText("Open settings").performClick()

        assertEquals(1, opened)
    }

    @Test
    fun aDeckListThatCannotBeReadShowsItsReason() {
        setOption(AnkiUiState(availability = AnkiAvailability.Ready, error = DomainError.AnkiWriteFailed))

        compose.onNodeWithText("AnkiDroid did not answer. Open AnkiDroid once, then try again.").assertIsDisplayed()
    }

    @Test
    fun theRowFitsANarrowScreenWithLargeText() {
        setOption(
            ready.copy(saveToAnki = true, deck = AnkiDeck(3, "English::Travel::Phrases for the airport")),
            size = Screen.Compact,
            fontScale = LARGE_FONT_SCALE,
        )

        compose.onNodeWithText("Also save to Anki").assertIsDisplayed()
        compose.onNodeWithText("Deck: English::Travel::Phrases for the airport").assertIsDisplayed()
        compose.onNodeWithText("Change").assertIsDisplayed()
    }

    private fun setOption(uiState: AnkiUiState, size: DpSize = Screen.Default, fontScale: Float = 1f) =
        compose.setRemnaContent(size = size, fontScale = fontScale) { AnkiOptionContent(uiState = uiState) }
}
