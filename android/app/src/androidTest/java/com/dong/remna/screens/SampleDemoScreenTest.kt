package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.DpSize
import com.dong.remna.core.domain.analysis.SampleKind
import com.dong.remna.feature.onboarding.ui.demo.SampleDemoResult
import com.dong.remna.feature.onboarding.ui.demo.SampleDemoScreen
import com.dong.remna.feature.onboarding.ui.demo.SampleDemoUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The demo before Sign in. */
class SampleDemoScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val eventResult = SampleDemoResult.Event(
        title = "Northside Design Meetup",
        date = "Saturday, December 5, 2026",
        time = "6:30 PM – 9:00 PM",
        place = "The Foundry, 44 Bridge St",
    )

    /** The picker says what the demo does. It does not promise the real AI here. */
    @Test
    fun theFirstStepShowsTheTwoSamplesAndSkip() {
        setScreen(SampleDemoUiState())

        compose.onNodeWithText("Tap one to see what Remnas finds in it.").assertIsDisplayed()
        compose.onNodeWithText("Tap one. Remnas analyzes it with the real AI.").assertDoesNotExist()
        compose.onNodeWithText("An event poster").assertIsDisplayed()
        compose.onNodeWithText("Skip").assertIsDisplayed()
    }

    @Test
    fun aTileHandsBackItsKind() {
        val chosen = mutableListOf<SampleKind>()
        setScreen(SampleDemoUiState(), onSampleChosen = { chosen += it })

        compose.onNodeWithText("A sentence with a new word").performClick()

        assertEquals(listOf(SampleKind.Word), chosen)
    }

    @Test
    fun whileReadingThereIsNoResultAndNoButton() {
        setScreen(SampleDemoUiState(screenshotUri = "file:///sample.png"))

        compose.onNodeWithContentDescription("Sample screenshot").assertIsDisplayed()
        compose.onNodeWithText("Example").assertDoesNotExist()
        compose.onNodeWithText("Try it with your screenshot").assertDoesNotExist()
    }

    /** The result is written by hand, so the screen must say it is an example. */
    @Test
    fun theResultIsLabelledAsAnExample() {
        setScreen(SampleDemoUiState(screenshotUri = "file:///sample.png", result = eventResult))

        compose.onNodeWithText("Here is what Remnas found").assertIsDisplayed()
        compose.onNodeWithText("Example").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Northside Design Meetup").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("The Foundry, 44 Bridge St").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theWordResultShowsItsMeaning() {
        setScreen(
            SampleDemoUiState(
                screenshotUri = "file:///sample.png",
                result = SampleDemoResult.Word(
                    word = "skepticism",
                    sentence = "The proposal was met with considerable skepticism from the board.",
                ),
            ),
        )

        compose.onNodeWithText("skepticism").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Doubt that something is true or good.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theButtonsCallBack() {
        var tried = 0
        var skipped = 0
        var back = 0
        setScreen(
            SampleDemoUiState(screenshotUri = "file:///sample.png", result = eventResult),
            onTryOwnScreenshot = { tried++ },
            onSkip = { skipped++ },
            onBackToSamples = { back++ },
        )

        compose.onNodeWithText("Try it with your screenshot").performClick()
        compose.onNodeWithText("Skip").performClick()
        compose.onNodeWithContentDescription("Go back").performClick()

        assertEquals(listOf(1, 1, 1), listOf(tried, skipped, back))
    }

    @Test
    fun theResultFitsANarrowPhoneAtTheLargeFontSize() {
        setScreen(
            SampleDemoUiState(screenshotUri = "file:///sample.png", result = eventResult),
            size = Screen.Compact,
            fontScale = LARGE_FONT_SCALE,
        )

        compose.onNodeWithText("Try it with your screenshot").assertIsDisplayed()
        compose.onNodeWithText("Skip").assertIsDisplayed()
        compose.onNodeWithText("The Foundry, 44 Bridge St").performScrollTo().assertIsDisplayed()
    }

    private fun setScreen(
        uiState: SampleDemoUiState,
        onSampleChosen: (SampleKind) -> Unit = {},
        onBackToSamples: () -> Unit = {},
        onTryOwnScreenshot: () -> Unit = {},
        onSkip: () -> Unit = {},
        size: DpSize = Screen.Default,
        fontScale: Float = 1f,
    ) = compose.setRemnaContent(size = size, fontScale = fontScale) {
        SampleDemoScreen(
            uiState = uiState,
            onSampleChosen = onSampleChosen,
            onBackToSamples = onBackToSamples,
            onTryOwnScreenshot = onTryOwnScreenshot,
            onSkip = onSkip,
        )
    }
}
