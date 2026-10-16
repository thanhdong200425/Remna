package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.designsystem.components.REMNA_TOAST_MILLIS
import com.dong.remna.core.domain.auth.AuthNotice
import com.dong.remna.feature.auth.ui.welcome.WelcomeScreen
import com.dong.remna.feature.auth.ui.welcome.WelcomeUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class WelcomeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theEmailFormAndGoogleButtonAreOnScreen() {
        var continued = 0
        setWelcome(WelcomeUiState(email = "an@example.com"), onContinue = { continued++ })

        compose.onNodeWithText("Sign in or sign up").assertIsDisplayed()
        compose.onNodeWithText(
            "Use your Google account or email. No account yet? We create one for you.",
        ).assertIsDisplayed()
        compose.onNodeWithText("Continue with Google").assertIsDisplayed()
        compose.onNodeWithText("Continue").performClick()
        assertEquals(1, continued)
    }

    @Test
    fun theProductPictureIsHiddenFromAccessibilityServices() {
        setWelcome()

        // The text on the calendar and on the flashcard in the hero.
        compose.onNodeWithText("14").assertDoesNotExist()
        compose.onNodeWithText("Aa").assertDoesNotExist()
    }

    @Test
    fun aDeletedAccountIsConfirmedWithAToast() {
        // The toast dismisses itself. Leave the clock stopped so the assertion sees it.
        compose.mainClock.autoAdvance = false
        setWelcome(WelcomeUiState(notice = AuthNotice.AccountDeleted))

        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithText("Your account was deleted.").assertIsDisplayed()
        compose.onNodeWithText("Sign in or sign up").assertIsDisplayed()
    }

    @Test
    fun noLineAboutADeletedAccountOnANormalStart() {
        setWelcome()

        compose.onNodeWithText("Your account was deleted.").assertDoesNotExist()
    }

    @Test
    fun theContinueButtonStaysOnScreenOnANarrowPhoneAtLargeText() {
        setWelcome(size = Screen.Compact, fontScale = LARGE_FONT_SCALE)

        compose.onNodeWithText("Continue").assertIsDisplayed()
        compose.onNodeWithText("Continue with Google").assertIsDisplayed()
    }

    @Test
    fun aGoogleErrorShowsAsAToastAndAsksToBeDismissedAfterItsTime() {
        var dismissed = 0
        compose.mainClock.autoAdvance = false
        setWelcome(
            uiState = WelcomeUiState(googleError = DomainError.GoogleSignInNotConfigured),
            onGoogleErrorShown = { dismissed++ },
        )

        compose.mainClock.advanceTimeBy(REMNA_TOAST_MILLIS - 500)
        compose.onNodeWithText("Google sign-in isn't configured.").assertIsDisplayed()
        assertEquals(0, dismissed)

        compose.mainClock.advanceTimeBy(1_000)
        assertEquals(1, dismissed)
    }

    @Test
    fun noToastWithoutAGoogleError() {
        setWelcome()

        compose.onNodeWithText("Google sign-in isn't configured.").assertDoesNotExist()
    }

    @Test
    fun theWholeContinueButtonIsOnScreenOnANarrowPhone() {
        setWelcome(size = Screen.Compact)

        // The picture gets shorter on a short screen. Without that, the screen edge cuts the button.
        val bottom = compose.onNodeWithText("Continue").getUnclippedBoundsInRoot().bottom
        assertTrue("The button ends at $bottom", bottom <= Screen.Compact.height)
    }

    private fun setWelcome(
        uiState: WelcomeUiState = WelcomeUiState(),
        size: DpSize = Screen.Default,
        fontScale: Float = 1f,
        onContinue: () -> Unit = {},
        onGoogleErrorShown: () -> Unit = {},
    ) = compose.setRemnaContent(size = size, fontScale = fontScale) {
        WelcomeScreen(
            uiState = uiState,
            onEmailChange = {},
            onContinue = onContinue,
            onGoogle = {},
            onGoogleErrorShown = onGoogleErrorShown,
        )
    }
}
