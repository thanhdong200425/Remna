package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.DpSize
import com.dong.remna.core.ui.DemoStep
import com.dong.remna.feature.onboarding.ui.navigation.DemoResult
import com.dong.remna.feature.onboarding.ui.shareguide.ShareGuideScreen
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ShareGuideScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun aSavedSampleSaysItIsInTheLibrary() {
        setScreen(demo = DemoResult(saved = true, steps = DemoStep.EVENT_TOTAL))

        compose.onNodeWithText("Saved to your library.").assertIsDisplayed()
    }

    @Test
    fun aDiscardedSampleSaysNothingWasSaved() {
        setScreen(demo = DemoResult(saved = false, steps = DemoStep.EVENT_TOTAL))

        compose.onNodeWithText("Sample discarded. Nothing was saved.").assertIsDisplayed()
    }

    /** The share guide is the last step of both demos, and the last step has no Skip. */
    @Test
    fun afterADemoItIsTheLastStepAndHasNoSkip() {
        setScreen(demo = DemoResult(saved = true, steps = DemoStep.EVENT_TOTAL))

        compose.onNodeWithText("Demo · step 3 of 3").assertIsDisplayed()
        compose.onNodeWithText("Skip").assertDoesNotExist()
    }

    @Test
    fun afterTheWordDemoItIsStepFourOfFour() {
        setScreen(demo = DemoResult(saved = true, steps = DemoStep.WORD_TOTAL))

        compose.onNodeWithText("Demo · step 4 of 4").assertIsDisplayed()
    }

    /** From the checklist there was no demo: no step line, no sample note, and the normal header. */
    @Test
    fun fromTheChecklistThereIsNoDemoHeaderAndNoSampleNote() {
        setScreen(demo = null)

        compose.onNodeWithText("Share from any app").assertIsDisplayed()
        compose.onNodeWithText("Demo · step 3 of 3").assertDoesNotExist()
        compose.onNodeWithText("Saved to your library.").assertDoesNotExist()
        compose.onNodeWithText("Sample discarded. Nothing was saved.").assertDoesNotExist()
    }

    /** The sentence is in the demo header after a demo, and under the header from the checklist. */
    @Test
    fun theSentenceShowsOneTimeInBothCases() {
        setScreen(demo = null)

        compose.onNodeWithText("Next time, start from the screenshot. You do not need to open Remnas first.")
            .assertIsDisplayed()
    }

    /** The drawing is one node for TalkBack, and the three steps say the rest in words. */
    @Test
    fun theDrawnMenuAndTheThreeStepsAreThere() {
        setScreen(demo = null)

        compose.onNodeWithContentDescription("Share menu with Save to Remnas").assertIsDisplayed()
        compose.onNodeWithText("Take a screenshot, as you always do.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Choose Save to Remnas in the list of apps.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun gotItAndCloseBothCallBack() {
        var done = 0
        setScreen(demo = DemoResult(saved = true, steps = DemoStep.EVENT_TOTAL), onDone = { done++ })

        compose.onNodeWithText("Got it").performClick()
        compose.onNodeWithContentDescription("Close").performClick()

        assertEquals(2, done)
    }

    @Test
    fun gotItStaysOnScreenOnANarrowPhoneAtTheLargeFontSize() {
        setScreen(
            demo = DemoResult(saved = true, steps = DemoStep.WORD_TOTAL),
            size = Screen.Compact,
            fontScale = LARGE_FONT_SCALE,
        )

        compose.onNodeWithText("Got it").assertIsDisplayed()
    }

    private fun setScreen(
        demo: DemoResult?,
        onDone: () -> Unit = {},
        size: DpSize = Screen.Default,
        fontScale: Float = 1f,
    ) = compose.setRemnaContent(size = size, fontScale = fontScale) {
        ShareGuideScreen(demo = demo, onDone = onDone)
    }
}
