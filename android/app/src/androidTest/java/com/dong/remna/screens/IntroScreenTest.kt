package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import com.dong.remna.core.domain.language.AppLanguage
import com.dong.remna.feature.onboarding.ui.intro.IntroContent
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.assertTextNotCut
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class IntroScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theFirstPageShowsItsTitleNextAndSkip() {
        setScreen()

        compose.onNodeWithText("Your screenshots, finally useful.").assertIsDisplayed()
        compose.onNodeWithText("Next").assertIsDisplayed()
        compose.onNodeWithText("Skip").assertIsDisplayed()
        compose.onNodeWithText("Get started").assertDoesNotExist()
    }

    @Test
    fun nextOpensThePageAfter() {
        setScreen()

        compose.onNodeWithText("Next").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("It finds what matters.").assertIsDisplayed()
    }

    /** Next does not end the intro. Only the button of the last page does. */
    @Test
    fun theLastPageSaysGetStartedAndEndsTheIntro() {
        var done = 0
        setScreen(onDone = { done++ })

        compose.onNodeWithText("Next").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Next").performClick()
        compose.waitForIdle()
        assertEquals(0, done)

        compose.onNodeWithText("Then it goes to your apps.").assertIsDisplayed()
        compose.onNodeWithText("Get started").performClick()

        assertEquals(1, done)
    }

    @Test
    fun skipEndsTheIntroFromTheFirstPage() {
        var done = 0
        setScreen(onDone = { done++ })

        compose.onNodeWithText("Skip").performClick()

        assertEquals(1, done)
    }

    /** The language button is on the first page only, at the level of Skip. */
    @Test
    fun theLanguageButtonIsOnTheFirstPageOnly() {
        setScreen()

        compose.onNodeWithText("English").assertIsDisplayed()

        compose.onNodeWithText("Next").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("It finds what matters.").assertIsDisplayed()
        compose.onNodeWithText("English").assertDoesNotExist()
    }

    /** The menu lists both languages, each in its own language. */
    @Test
    fun pickingALanguageInTheMenuCallsBack() {
        val picked = mutableListOf<AppLanguage>()
        setScreen(onPickLanguage = { picked += it })

        compose.onNodeWithText("English").performClick()
        compose.onNodeWithText("Tiếng Việt").assertIsDisplayed().performClick()
        compose.waitForIdle()

        assertEquals(listOf(AppLanguage.Vietnamese), picked)
        // The menu closed.
        compose.onNodeWithText("Tiếng Việt").assertDoesNotExist()
    }

    /** The button shows the language of the configuration, not a fixed one. */
    @Test
    fun aVietnamesePhoneShowsTiengVietOnTheButton() {
        compose.setRemnaContent(locale = "vi") { IntroContent(onDone = {}, onPickLanguage = {}) }

        compose.onNodeWithText("Tiếng Việt").assertIsDisplayed()
        compose.onNodeWithText("English").assertDoesNotExist()
    }

    /** The picture takes what is left. The title, the text and the button must stay whole. */
    @Test
    fun theTextAndTheButtonFitOnANarrowPhoneAtTheLargeFontSize() {
        setScreen(size = Screen.Compact, fontScale = LARGE_FONT_SCALE)

        compose.onNodeWithText("Your screenshots, finally useful.").assertIsDisplayed()
        compose.onNodeWithText("Share a screenshot with Remnas. It reads the picture and builds what you need.")
            .assertIsDisplayed()
        compose.onNodeWithText("Next", useUnmergedTree = true).assertIsDisplayed().assertTextNotCut()
        compose.onNodeWithText("Skip").assertIsDisplayed()
        compose.onNodeWithText("English", useUnmergedTree = true).assertIsDisplayed().assertTextNotCut()
    }

    private fun setScreen(
        onDone: () -> Unit = {},
        onPickLanguage: (AppLanguage) -> Unit = {},
        size: DpSize = Screen.Default,
        fontScale: Float = 1f,
    ) = compose.setRemnaContent(size = size, fontScale = fontScale) {
        IntroContent(onDone = onDone, onPickLanguage = onPickLanguage)
    }
}
