package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.feature.auth.ui.signup.CreatePasswordScreen
import com.dong.remna.feature.auth.ui.signup.CreatePasswordUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import com.dong.remna.support.textColor
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class CreatePasswordScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theHintShowsUntilThereIsAnError() {
        compose.setRemnaContent {
            CreatePasswordScreen(
                uiState = CreatePasswordUiState(email = "an@example.com"),
                onBack = {},
                onChangeEmail = {},
                onPasswordChange = {},
                onCreateAccount = {},
            )
        }

        compose.onNodeWithText("Create a password").assertIsDisplayed()
        compose.onNodeWithText("Use at least 8 characters.").assertIsDisplayed()
        compose.onNodeWithText("Create account").assertIsDisplayed()
    }

    @Test
    fun theHintIsMutedAtSevenCharacters() {
        compose.setRemnaContent {
            CreatePasswordScreen(
                uiState = CreatePasswordUiState(email = "an@example.com", password = "1234567"),
                onBack = {},
                onChangeEmail = {},
                onPasswordChange = {},
                onCreateAccount = {},
            )
        }

        assertEquals(RemnaColors.Muted, compose.onNodeWithText("Use at least 8 characters.").textColor())
    }

    @Test
    fun theHintTurnsGreenAtEightCharacters() {
        compose.setRemnaContent {
            CreatePasswordScreen(
                uiState = CreatePasswordUiState(email = "an@example.com", password = "12345678"),
                onBack = {},
                onChangeEmail = {},
                onPasswordChange = {},
                onCreateAccount = {},
            )
        }

        assertEquals(RemnaColors.Success, compose.onNodeWithText("Use at least 8 characters.").textColor())
    }

    @Test
    fun changeCallsOnChangeEmail() {
        var changed = 0
        compose.setRemnaContent {
            CreatePasswordScreen(
                uiState = CreatePasswordUiState(email = "an@example.com"),
                onBack = {},
                onChangeEmail = { changed++ },
                onPasswordChange = {},
                onCreateAccount = {},
            )
        }

        compose.onNodeWithText("Change").performClick()
        assertEquals(1, changed)
    }

    @Test
    fun createAccountStaysOnScreenOnANarrowPhoneAtLargeText() {
        compose.setRemnaContent(size = Screen.Compact, fontScale = LARGE_FONT_SCALE) {
            CreatePasswordScreen(
                uiState = CreatePasswordUiState(email = "an@example.com", password = "secret"),
                onBack = {},
                onChangeEmail = {},
                onPasswordChange = {},
                onCreateAccount = {},
            )
        }

        compose.onNodeWithText("Create account").assertIsDisplayed()
        compose.onNodeWithText("Change").assertIsDisplayed()
    }
}
