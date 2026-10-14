package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.dong.remna.core.common.DomainError
import com.dong.remna.feature.auth.ui.google.GoogleAccountScreen
import com.dong.remna.feature.auth.ui.google.GoogleAccountUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class GoogleAccountScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun googleAndTheCodeActionAreOnScreen() {
        var codes = 0
        compose.setRemnaContent {
            GoogleAccountScreen(
                uiState = GoogleAccountUiState(email = "an@example.com"),
                onBack = {},
                onChangeEmail = {},
                onGoogle = {},
                onEmailCode = { codes++ },
            )
        }

        compose.onNodeWithText("This email uses Google").assertIsDisplayed()
        compose.onNodeWithText("Sign in with the Google account for this email.").assertIsDisplayed()
        compose.onNodeWithText("Continue with Google").assertIsDisplayed()
        compose.onNodeWithText("Email me a code instead").performClick()
        assertEquals(1, codes)
    }

    @Test
    fun changeCallsOnChangeEmail() {
        var changed = 0
        compose.setRemnaContent {
            GoogleAccountScreen(
                uiState = GoogleAccountUiState(email = "an@example.com"),
                onBack = {},
                onChangeEmail = { changed++ },
                onGoogle = {},
                onEmailCode = {},
            )
        }

        compose.onNodeWithText("Change").performClick()
        assertEquals(1, changed)
    }

    @Test
    fun aGoogleErrorShowsAsAToast() {
        compose.setRemnaContent {
            GoogleAccountScreen(
                uiState = GoogleAccountUiState(
                    email = "an@example.com",
                    googleError = DomainError.GoogleSignInNotConfigured,
                ),
                onBack = {},
                onChangeEmail = {},
                onGoogle = {},
                onEmailCode = {},
            )
        }

        compose.onNodeWithText("Google sign-in isn't configured.").assertIsDisplayed()
    }

    @Test
    fun theGoogleButtonStaysOnScreenOnANarrowPhoneAtLargeText() {
        compose.setRemnaContent(size = Screen.Compact, fontScale = LARGE_FONT_SCALE) {
            GoogleAccountScreen(
                uiState = GoogleAccountUiState(email = "an@example.com"),
                onBack = {},
                onChangeEmail = {},
                onGoogle = {},
                onEmailCode = {},
            )
        }

        compose.onNodeWithText("Continue with Google").assertIsDisplayed()
        compose.onNodeWithText("an@example.com").assertIsDisplayed()
    }
}
