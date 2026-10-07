package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.dong.remna.feature.splash.ui.SPLASH_MILLIS
import com.dong.remna.feature.splash.ui.SplashScreen
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SplashScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theWordmarkAndTheTaglineAreOnScreenWhenTheAnimationEnds() {
        compose.mainClock.autoAdvance = false
        compose.setRemnaContent { SplashScreen(onFinished = {}) }

        compose.mainClock.advanceTimeBy(SPLASH_MILLIS)

        compose.onNodeWithContentDescription("Remnas").assertIsDisplayed()
        compose.onNodeWithText("Turn screenshots into actions").assertIsDisplayed()
    }

    @Test
    fun itFinishesOnceAndOnlyAfterTheFullTime() {
        var finished = 0
        compose.mainClock.autoAdvance = false
        compose.setRemnaContent { SplashScreen(onFinished = { finished++ }) }

        compose.mainClock.advanceTimeBy(SPLASH_MILLIS - 200)
        assertEquals(0, finished)

        compose.mainClock.advanceTimeBy(1_000)
        assertEquals(1, finished)
    }

    @Test
    fun theTextStaysOnScreenOnANarrowPhoneAtLargeText() {
        compose.mainClock.autoAdvance = false
        compose.setRemnaContent(size = Screen.Compact, fontScale = LARGE_FONT_SCALE) {
            SplashScreen(onFinished = {})
        }

        compose.mainClock.advanceTimeBy(SPLASH_MILLIS)

        compose.onNodeWithContentDescription("Remnas").assertIsDisplayed()
        compose.onNodeWithText("Turn screenshots into actions").assertIsDisplayed()
    }
}
