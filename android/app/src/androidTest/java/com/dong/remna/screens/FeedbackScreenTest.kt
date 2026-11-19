package com.dong.remna.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.feedback.FeedbackCategory
import com.dong.remna.feature.profile.ui.FeedbackError
import com.dong.remna.feature.profile.ui.FeedbackScreen
import com.dong.remna.feature.profile.ui.FeedbackUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.assertTextNotCut
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Help & feedback. New on 2026-10-14. */
class FeedbackScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun anEmptyScreenAsksForAMessageAndSendIsOff() {
        compose.setRemnaContent { FeedbackScreen(uiState = FeedbackUiState()) }

        compose.onNodeWithText("Help & feedback").assertIsDisplayed()
        compose.onNodeWithText("Tell us about a problem or an idea.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Your message").assertIsDisplayed()
        compose.onNodeWithContentDescription("Feedback type").assertIsDisplayed()
        compose.onNodeWithText("Other").assertIsDisplayed()
        compose.onNodeWithText("0 / 2000").assertIsDisplayed()
        compose.onNodeWithText("Send").assertIsDisplayed().assertIsNotEnabled()
    }

    @Test
    fun selectingEachFeedbackTypeKeepsTheMessage() {
        var category by mutableStateOf(FeedbackCategory.Other)
        compose.setRemnaContent {
            FeedbackScreen(
                uiState = FeedbackUiState(message = "Hello", category = category),
                onCategoryChange = { category = it },
            )
        }

        listOf(
            "Bug report" to FeedbackCategory.Bug,
            "Feature request" to FeedbackCategory.Enhancement,
            "Other" to FeedbackCategory.Other,
        ).forEach { (label, expected) ->
            compose.onNodeWithContentDescription("Feedback type").performClick()
            compose.onNodeWithText(label).performClick()
            compose.onNodeWithText(label).assertIsDisplayed()
            assertEquals(expected, category)
            compose.onNodeWithText("Hello").assertIsDisplayed()
        }
    }

    @Test
    fun typingSendAndBackCallBack() {
        // The screen holds no text of its own, so the test keeps it, like the ViewModel does.
        var message by mutableStateOf("Hello")
        val taps = mutableListOf<String>()
        compose.setRemnaContent {
            FeedbackScreen(
                uiState = FeedbackUiState(message = message),
                onBack = { taps += "back" },
                onMessageChange = { message = it },
                onSend = { taps += "send" },
            )
        }

        compose.onNodeWithText("5 / 2000").assertIsDisplayed()
        compose.onNodeWithContentDescription("Your message").performTextReplacement("Hello again")
        compose.onNodeWithText("Send").assertIsEnabled().performClick()
        compose.onNodeWithContentDescription("Go back").performClick()

        assertEquals("Hello again", message)
        assertEquals(listOf("send", "back"), taps)
    }

    /** The text is not cut for the user. The count says how much is too much, and Send is off. */
    @Test
    fun aMessageThatIsTooLongKeepsItsTextAndTurnsSendOff() {
        compose.setRemnaContent { FeedbackScreen(uiState = FeedbackUiState(message = "a".repeat(2_001))) }

        // The long text moves the count off the screen.
        compose.onNodeWithText("2001 / 2000").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Send").assertIsNotEnabled()
    }

    /** The button shows a spinner in place of its label, and the text cannot change under the request. */
    @Test
    fun nothingCanChangeWhileTheMessageIsOnTheWay() {
        compose.setRemnaContent { FeedbackScreen(uiState = FeedbackUiState(message = "Hello", sending = true)) }

        compose.onNodeWithText("Send").assertDoesNotExist()
        compose.onNodeWithContentDescription("Your message").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Feedback type").assertIsNotEnabled()
    }

    /** The shared network texts end with "tap Retry". This screen has Send, so it has its own text. */
    @Test
    fun aFailedSendNamesTheSendButton() {
        compose.setRemnaContent {
            FeedbackScreen(uiState = FeedbackUiState(message = "Hello", error = FeedbackError.Failed))
        }

        compose
            .onNodeWithText("Something went wrong. Check your connection, then tap Send again.")
            .assertIsDisplayed()
        compose.onNodeWithText("Send").assertIsEnabled()
    }

    @Test
    fun tooManyMessagesSaysWhenToTryAgain() {
        compose.setRemnaContent {
            FeedbackScreen(uiState = FeedbackUiState(message = "Hello", error = FeedbackError.RateLimited))
        }

        compose.onNodeWithText("You sent too many messages today. Try again tomorrow.").assertIsDisplayed()
    }

    @Test
    fun aRefusedMessageShowsTheSentenceOfTheServer() {
        compose.setRemnaContent {
            FeedbackScreen(
                uiState = FeedbackUiState(
                    message = "Hello",
                    error = FeedbackError.Refused(
                        DomainError.Api(
                            status = 400,
                            code = "INVALID_FEEDBACK",
                            message = "The message is not valid.",
                            fieldErrors = mapOf("message" to "Write 1 to 2,000 characters."),
                        ),
                    ),
                ),
            )
        }

        compose.onNodeWithText("Write 1 to 2,000 characters.").assertIsDisplayed()
    }

    @Test
    fun theButtonAndTheCountFitANarrowPhoneAtLargeText() {
        compose.setRemnaContent(size = Screen.Compact, fontScale = LARGE_FONT_SCALE) {
            FeedbackScreen(uiState = FeedbackUiState(message = "Hello", error = FeedbackError.Failed))
        }

        compose.onNodeWithText("Send", useUnmergedTree = true).assertIsDisplayed().assertTextNotCut()
        compose.onNodeWithText("5 / 2000").performScrollTo().assertIsDisplayed()
    }
}
