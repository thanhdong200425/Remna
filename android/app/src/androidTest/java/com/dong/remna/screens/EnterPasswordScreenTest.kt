package com.dong.remna.screens

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.dong.remna.feature.auth.ui.password.EnterPasswordScreen
import com.dong.remna.feature.auth.ui.password.EnterPasswordUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class EnterPasswordScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun signInAndTheTwoTextActionsAreOnScreen() {
        var codes = 0
        var forgot = 0
        compose.setRemnaContent {
            EnterPasswordScreen(
                uiState = EnterPasswordUiState(email = "an@example.com", password = "secret"),
                onBack = {},
                onChangeEmail = {},
                onPasswordChange = {},
                onSignIn = {},
                onEmailCode = { codes++ },
                onForgotPassword = { forgot++ },
            )
        }

        compose.onNodeWithText("Enter your password").assertIsDisplayed()
        compose.onNodeWithText("an@example.com").assertIsDisplayed()
        compose.onNodeWithText("Email me a code instead").performClick()
        compose.onNodeWithText("Forgot password?").performClick()
        assertEquals(1, codes)
        assertEquals(1, forgot)
    }

    @Test
    fun changeCallsOnChangeEmail() {
        var changed = 0
        compose.setRemnaContent {
            EnterPasswordScreen(
                uiState = EnterPasswordUiState(email = "an@example.com"),
                onBack = {},
                onChangeEmail = { changed++ },
                onPasswordChange = {},
                onSignIn = {},
                onEmailCode = {},
                onForgotPassword = {},
            )
        }

        compose.onNodeWithText("EMAIL").assertIsDisplayed()
        compose.onNodeWithText("Change").performClick()
        assertEquals(1, changed)
    }

    @Test
    fun theEyeButtonShowsAndHidesThePassword() {
        compose.setRemnaContent {
            EnterPasswordScreen(
                uiState = EnterPasswordUiState(email = "an@example.com", password = "hunter22"),
                onBack = {},
                onChangeEmail = {},
                onPasswordChange = {},
                onSignIn = {},
                onEmailCode = {},
                onForgotPassword = {},
            )
        }

        compose.onNodeWithContentDescription("Hide password").assertDoesNotExist()
        assertEquals("••••••••", shownPassword())

        compose.onNodeWithContentDescription("Show password").performClick()
        assertEquals("hunter22", shownPassword())
        compose.onNodeWithContentDescription("Show password").assertDoesNotExist()

        compose.onNodeWithContentDescription("Hide password").performClick()
        assertEquals("••••••••", shownPassword())
        compose.onNodeWithContentDescription("Show password").assertIsDisplayed()
    }

    /** The text the field draws. The field's own value is the same in both states. */
    private fun shownPassword(): String = compose.onNodeWithContentDescription("Password")
        .fetchSemanticsNode()
        .config[SemanticsProperties.EditableText]
        .text

    @Test
    fun signInStaysOnScreenOnANarrowPhoneAtLargeText() {
        compose.setRemnaContent(size = Screen.Compact, fontScale = LARGE_FONT_SCALE) {
            EnterPasswordScreen(
                uiState = EnterPasswordUiState(email = "an@example.com", password = "secret"),
                onBack = {},
                onChangeEmail = {},
                onPasswordChange = {},
                onSignIn = {},
                onEmailCode = {},
                onForgotPassword = {},
            )
        }

        compose.onNodeWithText("Sign in").assertIsDisplayed()
        compose.onNodeWithText("Forgot password?").assertIsDisplayed()
    }
}
