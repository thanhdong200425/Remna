package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.dong.remna.core.domain.anki.AnkiDeck
import com.dong.remna.core.ui.anki.AnkiDeckList
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The list of AnkiDroid decks the user picks from. New in step 2. */
class AnkiDeckListTest {

    @get:Rule
    val compose = createComposeRule()

    private val default = AnkiDeck(id = 1, name = "Default")
    private val english = AnkiDeck(id = 2, name = "English")

    @Test
    fun everyDeckIsListedUnderTheTitle() {
        compose.setRemnaContent { AnkiDeckList(decks = listOf(default, english), selected = null, onDeckPicked = {}) }

        compose.onNodeWithText("Choose a deck").assertIsDisplayed()
        compose.onNodeWithText("Default").assertIsDisplayed().assertIsNotSelected()
        compose.onNodeWithText("English").assertIsDisplayed().assertIsNotSelected()
    }

    @Test
    fun theRememberedDeckIsMarked() {
        compose.setRemnaContent {
            AnkiDeckList(decks = listOf(default, english), selected = english, onDeckPicked = {})
        }

        compose.onNodeWithText("English").assertIsSelected()
        compose.onNodeWithText("Default").assertIsNotSelected()
    }

    @Test
    fun tappingADeckHandsItBack() {
        val picked = mutableListOf<AnkiDeck>()
        compose.setRemnaContent {
            AnkiDeckList(decks = listOf(default, english), selected = null, onDeckPicked = { picked += it })
        }

        compose.onNodeWithText("English").performClick()

        assertEquals(listOf(english), picked)
    }

    /** Anki names a deck inside another deck "Parent::Child", so names get long. */
    @Test
    fun aLongDeckNameWrapsOnANarrowScreenWithLargeText() {
        val long = AnkiDeck(id = 3, name = "English::Travel::Phrases for the airport and the hotel")
        compose.setRemnaContent(size = Screen.Compact, fontScale = LARGE_FONT_SCALE) {
            AnkiDeckList(decks = listOf(default, long), selected = null, onDeckPicked = {})
        }

        compose.onNodeWithText(long.name).assertIsDisplayed()
        compose.onNodeWithText("Default").assertIsDisplayed()
    }
}
