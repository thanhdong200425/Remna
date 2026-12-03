package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.DpSize
import com.dong.remna.core.domain.onboarding.AcquisitionChannel
import com.dong.remna.feature.onboarding.ui.acquisition.AcquisitionContent
import com.dong.remna.feature.onboarding.ui.acquisition.AcquisitionUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.assertTextNotCut
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** "Where did you hear about Remnas?" between the intro and the demo (vc11). */
class AcquisitionScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val labels = listOf(
        "Play Store",
        "TikTok",
        "YouTube",
        "Instagram",
        "Product Hunt",
        "Hacker News",
        "Google search",
        "AI chat (ChatGPT, Gemini…)",
        "A friend",
        "Other",
    )

    @Test
    fun everyAnswerAndSkipShow() {
        setScreen()

        compose.onNodeWithText("Where did you hear about Remnas?").assertIsDisplayed()
        labels.forEach { compose.onNodeWithText(it).performScrollTo().assertIsDisplayed() }
        compose.onNodeWithText("Skip").assertIsDisplayed()
        compose.onNodeWithText("Continue").assertDoesNotExist()
    }

    @Test
    fun aTapSendsItsChannel() {
        val tapped = mutableListOf<AcquisitionChannel>()
        setScreen(onChannel = { tapped += it })

        compose.onNodeWithText("Hacker News").performScrollTo().performClick()

        assertEquals(listOf(AcquisitionChannel.HackerNews), tapped)
    }

    @Test
    fun skipCallsBack() {
        var skips = 0
        setScreen(onSkip = { skips++ })

        compose.onNodeWithText("Skip").performClick()

        assertEquals(1, skips)
    }

    @Test
    fun otherOpenShowsTheFieldAndContinue() {
        var submitted = 0
        setScreen(state = state(otherOpen = true), onOtherSubmitted = { submitted++ })

        compose.onNodeWithText("Where? (optional)").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Continue").assertIsDisplayed().performClick()

        assertEquals(1, submitted)
    }

    /** The longest Vietnamese texts on the smallest phone at the large font size. */
    @Test
    fun vietnameseTextsFitOnANarrowPhoneAtTheLargeFontSize() {
        compose.setRemnaContent(size = Screen.Compact, fontScale = LARGE_FONT_SCALE, locale = "vi") {
            AcquisitionContent(state(otherOpen = true), {}, {}, {}, {})
        }

        compose.onNodeWithText("Bạn biết Remnas từ đâu?").assertIsDisplayed()
        compose.onNodeWithText("Bỏ qua", useUnmergedTree = true).assertIsDisplayed().assertTextNotCut()
        compose.onNodeWithText("Tìm trên Google", useUnmergedTree = true).performScrollTo().assertTextNotCut()
        compose.onNodeWithText(
            "AI chat (ChatGPT, Gemini…)",
            useUnmergedTree = true,
        ).performScrollTo().assertTextNotCut()
        compose.onNodeWithText("Tiếp tục", useUnmergedTree = true).assertIsDisplayed().assertTextNotCut()
    }

    private fun state(otherOpen: Boolean = false) =
        AcquisitionUiState(channels = AcquisitionChannel.entries, otherOpen = otherOpen)

    private fun setScreen(
        state: AcquisitionUiState = state(),
        onChannel: (AcquisitionChannel) -> Unit = {},
        onOtherSubmitted: () -> Unit = {},
        onSkip: () -> Unit = {},
        size: DpSize = Screen.Default,
    ) = compose.setRemnaContent(size = size) {
        AcquisitionContent(
            state = state,
            onChannel = onChannel,
            onNoteChanged = {},
            onOtherSubmitted = onOtherSubmitted,
            onSkip = onSkip,
        )
    }
}
