package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import com.dong.remna.feature.profile.ui.ProfileScreen
import com.dong.remna.feature.profile.ui.ProfileUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ProfileScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val signedIn = ProfileUiState(email = "an@example.com")

    /** "Delete account" is on the screen and in the dialog. This is the one in the dialog. */
    private val confirmInDialog = hasText("Delete account") and hasAnyAncestor(isDialog())

    @Test
    fun theEmailAndBothActionsAreOnScreen() {
        setProfile(signedIn)

        compose.onNodeWithText("Profile").assertIsDisplayed()
        compose.onNodeWithText("an@example.com").assertIsDisplayed()
        compose.onNodeWithText("Sign out").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText("Delete account").assertIsDisplayed().assertIsEnabled()
    }

    /** Profile is a tab, so it has the nav bar with its own tab selected and no back arrow. */
    @Test
    fun theNavBarShowsProfileAsTheSelectedTab() {
        setProfile(signedIn)

        compose.onNodeWithContentDescription("Profile").assertIsSelected()
        compose.onNodeWithContentDescription("Home").assertIsNotSelected()
        compose.onNodeWithContentDescription("Library").assertIsNotSelected()
        compose.onNodeWithContentDescription("Go back").assertDoesNotExist()
    }

    @Test
    fun theOtherTabsAndTheScreenshotActionCallBack() {
        var homes = 0
        var libraries = 0
        var scans = 0
        compose.setRemnaContent {
            ProfileScreen(
                uiState = signedIn,
                onHomeClick = { homes++ },
                onLibraryClick = { libraries++ },
                onChooseScreenshotClick = { scans++ },
            )
        }

        compose.onNodeWithContentDescription("Home").performClick()
        compose.onNodeWithContentDescription("Library").performClick()
        compose.onNodeWithContentDescription("Choose a screenshot").performClick()

        assertEquals(1, homes)
        assertEquals(1, libraries)
        assertEquals(1, scans)
    }

    @Test
    fun signOutCallsBack() {
        var outs = 0
        compose.setRemnaContent { ProfileScreen(uiState = signedIn, onSignOut = { outs++ }) }

        compose.onNodeWithText("Sign out").performClick()

        assertEquals(1, outs)
    }

    @Test
    fun deleteAsksBeforeItDeletes() {
        var deletes = 0
        compose.setRemnaContent {
            ProfileScreen(uiState = signedIn, onDeleteAccount = { deletes++ })
        }

        compose.onNodeWithText("Delete account").performClick()
        assertEquals(0, deletes)

        compose.onNodeWithText("Delete your account?").assertIsDisplayed()
        // The dialog says what is deleted, and that events in the calendar stay.
        compose.onNode(hasText("your saved items and your screenshots", substring = true)).assertIsDisplayed()
        compose.onNode(hasText("Events already added to your calendar stay there.", substring = true))
            .assertIsDisplayed()

        compose.onNode(confirmInDialog).performClick()

        assertEquals(1, deletes)
        compose.onNodeWithText("Delete your account?").assertDoesNotExist()
    }

    @Test
    fun cancelClosesTheDialogAndDeletesNothing() {
        var deletes = 0
        compose.setRemnaContent {
            ProfileScreen(uiState = signedIn, onDeleteAccount = { deletes++ })
        }

        compose.onNodeWithText("Delete account").performClick()
        compose.onNodeWithText("Cancel").performClick()

        assertEquals(0, deletes)
        compose.onNodeWithText("Delete your account?").assertDoesNotExist()
    }

    @Test
    fun bothActionsAreOffWhileTheDeleteRuns() {
        setProfile(signedIn.copy(deleting = true))

        compose.onNodeWithText("Deleting your account…").assertIsDisplayed().assertIsNotEnabled()
        compose.onNodeWithText("Sign out").assertIsNotEnabled()
    }

    @Test
    fun aFailedDeleteSaysSoAndCanBeTriedAgain() {
        setProfile(signedIn.copy(deleteFailed = true))

        compose
            .onNodeWithText("Something went wrong. Check your connection, then tap Delete account again.")
            .assertIsDisplayed()
        compose.onNodeWithText("Delete account").assertIsEnabled()
    }

    /**
     * The nav bar floats over the screen, and Delete account does not scroll. `assertIsDisplayed`
     * is true also for a node that is under the bar, so this test compares the two positions.
     */
    @Test
    fun deleteAccountEndsAboveTheNavBar() {
        setProfile(signedIn.copy(deleteFailed = true), size = Screen.Compact, fontScale = LARGE_FONT_SCALE)

        val deleteBottom = compose.onNodeWithText("Delete account").getUnclippedBoundsInRoot().bottom
        val barTop = compose.onNodeWithContentDescription("Profile").getUnclippedBoundsInRoot().top

        assertTrue("Delete account ($deleteBottom) is under the nav bar ($barTop)", deleteBottom <= barTop)
    }

    @Test
    fun everythingStaysOnScreenOnANarrowPhoneAtLargeText() {
        setProfile(
            ProfileUiState(
                email = "a.very.long.name.for.an.email.address@a-long-company-name.example.com",
                deleteFailed = true,
            ),
            size = Screen.Compact,
            fontScale = LARGE_FONT_SCALE,
        )

        compose.onNodeWithText("Sign out").assertIsDisplayed()
        compose.onNodeWithText("Delete account").assertIsDisplayed()
        compose.onNodeWithContentDescription("Choose a screenshot").assertIsDisplayed()
    }

    /** Only the font size: a dialog is its own window, so the forced screen size does not reach it. */
    @Test
    fun theDialogButtonsStayOnScreenAtLargeText() {
        setProfile(signedIn, fontScale = LARGE_FONT_SCALE)

        compose.onNodeWithText("Delete account").performClick()

        compose.onNodeWithText("Cancel").assertIsDisplayed()
        compose.onNode(confirmInDialog).assertIsDisplayed()
    }

    private fun setProfile(uiState: ProfileUiState, size: DpSize = Screen.Default, fontScale: Float = 1f) =
        compose.setRemnaContent(size = size, fontScale = fontScale) {
            ProfileScreen(uiState = uiState)
        }
}
