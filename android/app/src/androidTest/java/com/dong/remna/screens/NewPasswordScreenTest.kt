package com.dong.remna.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.feature.auth.ui.reset.NewPasswordScreen
import com.dong.remna.feature.auth.ui.reset.NewPasswordUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import com.dong.remna.support.textColor
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class NewPasswordScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theNewPasswordFormShowsTheHint() {
        compose.setRemnaContent {
            NewPasswordScreen(
                uiState = NewPasswordUiState(email = "an@example.com", code = "482913"),
                onBack = {},
                onChangeEmail = {},
                onPasswordChange = {},
                onSave = {},
            )
        }

        compose.onNodeWithText("Choose a new password").assertIsDisplayed()
        compose.onNodeWithText("Use at least 8 characters.").assertIsDisplayed()
        compose.onNodeWithText("Save and sign in").assertIsDisplayed()
    }

    @Test
    fun theHintIsMutedAtSevenCharactersAndGreenAtEight() {
        var password by mutableStateOf("1234567")
        compose.setRemnaContent {
            NewPasswordScreen(
                uiState = NewPasswordUiState(email = "an@example.com", code = "482913", password = password),
                onBack = {},
                onChangeEmail = {},
                onPasswordChange = {},
                onSave = {},
            )
        }

        assertEquals(RemnaColors.Muted, compose.onNodeWithText("Use at least 8 characters.").textColor())
        password = "12345678"
        compose.waitForIdle()
        assertEquals(RemnaColors.Success, compose.onNodeWithText("Use at least 8 characters.").textColor())
    }

    @Test
    fun changeCallsOnChangeEmail() {
        var changed = 0
        compose.setRemnaContent {
            NewPasswordScreen(
                uiState = NewPasswordUiState(email = "an@example.com", code = "482913"),
                onBack = {},
                onChangeEmail = { changed++ },
                onPasswordChange = {},
                onSave = {},
            )
        }

        compose.onNodeWithText("Change").performClick()
        assertEquals(1, changed)
    }

    @Test
    fun saveStaysOnScreenOnANarrowPhoneAtLargeText() {
        compose.setRemnaContent(size = Screen.Compact, fontScale = LARGE_FONT_SCALE) {
            NewPasswordScreen(
                uiState = NewPasswordUiState(email = "an@example.com", code = "482913", password = "secret"),
                onBack = {},
                onChangeEmail = {},
                onPasswordChange = {},
                onSave = {},
            )
        }

        compose.onNodeWithText("Save and sign in").assertIsDisplayed()
        compose.onNodeWithText("an@example.com").assertIsDisplayed()
    }
}
