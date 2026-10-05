package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.dong.remna.core.domain.auth.CodePurpose
import com.dong.remna.feature.auth.ui.code.EnterCodeScreen
import com.dong.remna.feature.auth.ui.code.EnterCodeUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class EnterCodeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun aLoginCodeShowsTheCountdownAndTheEmail() {
        compose.setRemnaContent {
            EnterCodeScreen(
                uiState = EnterCodeUiState(
                    email = "an@example.com",
                    purpose = CodePurpose.Login,
                    secondsRemaining = 42,
                ),
                onBack = {},
                onDifferentEmail = {},
                onCodeChange = {},
                onResend = {},
            )
        }

        compose.onNodeWithText("Check your email").assertIsDisplayed()
        compose.onNodeWithText("Enter the 6-digit code we sent to an@example.com.").assertIsDisplayed()
        compose.onNodeWithText("Resend code in 0:42").assertIsDisplayed()
    }

    @Test
    fun resendIsTappableOnceTheCountdownIsDone() {
        var resent = 0
        compose.setRemnaContent(size = Screen.Compact, fontScale = LARGE_FONT_SCALE) {
            EnterCodeScreen(
                uiState = EnterCodeUiState(
                    email = "an@example.com",
                    purpose = CodePurpose.Signup,
                    secondsRemaining = 0,
                ),
                onBack = {},
                onDifferentEmail = {},
                onCodeChange = {},
                onResend = { resent++ },
            )
        }

        compose.onNodeWithText("Verify your email").assertIsDisplayed()
        compose.onNodeWithText("Resend code").performClick()
        compose.onNodeWithText("Use a different email").assertIsDisplayed()
        assertEquals(1, resent)
    }
}
