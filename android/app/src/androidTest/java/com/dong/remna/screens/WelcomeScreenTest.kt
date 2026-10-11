package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.dong.remna.feature.auth.ui.welcome.WelcomeScreen
import com.dong.remna.feature.auth.ui.welcome.WelcomeUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class WelcomeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theEmailFormAndGoogleButtonAreOnScreen() {
        var continued = 0
        compose.setRemnaContent {
            WelcomeScreen(
                uiState = WelcomeUiState(email = "an@example.com"),
                onEmailChange = {},
                onContinue = { continued++ },
                onGoogle = {},
            )
        }

        compose.onNodeWithText("Sign in").assertIsDisplayed()
        compose.onNodeWithText("Use your Google account or email.").assertIsDisplayed()
        compose.onNodeWithText("Continue with Google").assertIsDisplayed()
        compose.onNodeWithText("Continue").performClick()
        assertEquals(1, continued)
    }

    @Test
    fun theProductPictureIsHiddenFromAccessibilityServices() {
        compose.setRemnaContent {
            WelcomeScreen(
                uiState = WelcomeUiState(),
                onEmailChange = {},
                onContinue = {},
                onGoogle = {},
            )
        }

        // The text on the calendar and on the flashcard in the hero.
        compose.onNodeWithText("14").assertDoesNotExist()
        compose.onNodeWithText("Aa").assertDoesNotExist()
    }

    @Test
    fun aDeletedAccountIsConfirmedAboveTheTitle() {
        compose.setRemnaContent {
            WelcomeScreen(
                uiState = WelcomeUiState(accountDeleted = true),
                onEmailChange = {},
                onContinue = {},
                onGoogle = {},
            )
        }

        compose.onNodeWithText("Your account was deleted.").assertIsDisplayed()
        compose.onNodeWithText("Sign in").assertIsDisplayed()
    }

    @Test
    fun noLineAboutADeletedAccountOnANormalStart() {
        compose.setRemnaContent {
            WelcomeScreen(
                uiState = WelcomeUiState(),
                onEmailChange = {},
                onContinue = {},
                onGoogle = {},
            )
        }

        compose.onNodeWithText("Your account was deleted.").assertDoesNotExist()
    }

    @Test
    fun theContinueButtonStaysOnScreenOnANarrowPhoneAtLargeText() {
        compose.setRemnaContent(size = Screen.Compact, fontScale = LARGE_FONT_SCALE) {
            WelcomeScreen(
                uiState = WelcomeUiState(),
                onEmailChange = {},
                onContinue = {},
                onGoogle = {},
            )
        }

        compose.onNodeWithText("Continue").assertIsDisplayed()
        compose.onNodeWithText("Continue with Google").assertIsDisplayed()
    }
}
