package com.dong.remna.screens

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.dong.remna.navigation.SessionGate
import com.dong.remna.navigation.SessionState
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SessionGateTest {
    @get:Rule
    val compose = createComposeRule()

    private var session by mutableStateOf<SessionState>(SessionState.Loading)
    private var splashShowing by mutableStateOf(false)

    /** How many times the signed-in content started from nothing. */
    private var appStarts = 0

    private fun setGate() {
        compose.setRemnaContent {
            SessionGate(
                session = session,
                splashShowing = splashShowing,
                signedOut = { Text("auth screens") },
                signedIn = {
                    remember { appStarts++ }
                    Text("the app")
                },
            )
        }
    }

    @Test
    fun nothingShowsWhileTheSessionIsLoading() {
        setGate()

        compose.onNodeWithText("auth screens").assertDoesNotExist()
        compose.onNodeWithText("the app").assertDoesNotExist()
    }

    @Test
    fun aSignedOutUserSeesOnlyTheAuthScreens() {
        session = SessionState.SignedOut
        setGate()

        compose.onNodeWithText("auth screens").assertIsDisplayed()
        compose.onNodeWithText("the app").assertDoesNotExist()
    }

    @Test
    fun theAuthScreensWaitForTheSplashToEnd() {
        session = SessionState.SignedOut
        splashShowing = true
        setGate()
        compose.onNodeWithText("auth screens").assertDoesNotExist()

        splashShowing = false

        compose.onNodeWithText("auth screens").assertIsDisplayed()
    }

    @Test
    fun aSignedInUserSeesTheAppAlsoUnderTheSplash() {
        session = SessionState.SignedIn("user_1")
        splashShowing = true
        setGate()

        compose.onNodeWithText("the app").assertIsDisplayed()
        compose.onNodeWithText("auth screens").assertDoesNotExist()
    }

    @Test
    fun signingInReplacesTheAuthScreensWithTheApp() {
        session = SessionState.SignedOut
        setGate()

        session = SessionState.SignedIn("user_1")

        compose.onNodeWithText("the app").assertIsDisplayed()
        compose.onNodeWithText("auth screens").assertDoesNotExist()
    }

    @Test
    fun aDifferentUserStartsTheAppAgain() {
        session = SessionState.SignedIn("user_1")
        setGate()
        compose.waitForIdle()
        assertEquals(1, appStarts)

        session = SessionState.SignedIn("user_2")
        compose.waitForIdle()

        assertEquals(2, appStarts)
    }
}
