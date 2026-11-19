package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.DpSize
import com.dong.remna.core.common.DomainError
import com.dong.remna.feature.profile.ui.NameError
import com.dong.remna.feature.profile.ui.UserSettingsScreen
import com.dong.remna.feature.profile.ui.UserSettingsUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.assertTextNotCut
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * User settings. The tests of Sign out and Delete account moved here from `ProfileScreenTest` on
 * 2026-10-14, with the code.
 */
class UserSettingsScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val signedIn = UserSettingsUiState(email = "an@example.com", hasPassword = true)

    /** "Delete account" is on the screen and in the dialog. This is the one in the dialog. */
    private val confirmInDialog = hasText("Delete account") and hasAnyAncestor(isDialog())

    /** "Sign out" is on the screen and in its dialog. This is the one in the dialog. */
    private val signOutInDialog = hasText("Sign out") and hasAnyAncestor(isDialog())

    @Test
    fun theNameTheEmailTheSignInMethodAndBothActionsAreOnScreen() {
        setSettings(signedIn.copy(name = "An", savedName = "An"))

        compose.onNodeWithText("User settings").assertIsDisplayed()
        compose.onNodeWithContentDescription("Name").assertIsDisplayed()
        compose.onNodeWithText("An").assertIsDisplayed()
        compose.onNodeWithText("an@example.com").assertIsDisplayed()
        // The label "EMAIL" is in capitals, so "Email" is the sign-in method.
        compose.onNodeWithText("Email").assertIsDisplayed()
        compose.onNodeWithText("Sign out").performScrollTo().assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText("Delete account").performScrollTo().assertIsDisplayed().assertIsEnabled()
    }

    @Test
    fun theSignInMethodFollowsTheAccount() {
        setSettings(signedIn.copy(hasPassword = false, hasGoogle = true))
        compose.onNodeWithText("Google").assertIsDisplayed()
    }

    @Test
    fun anAccountWithBothMethodsNamesBoth() {
        setSettings(signedIn.copy(hasGoogle = true))
        compose.onNodeWithText("Google and email").assertIsDisplayed()
    }

    @Test
    fun theBackArrowCallsBack() {
        var backs = 0
        compose.setRemnaContent { UserSettingsScreen(uiState = signedIn, onBack = { backs++ }) }

        compose.onNodeWithContentDescription("Go back").performClick()

        assertEquals(1, backs)
    }

    // --- the name -------------------------------------------------------------------------------

    @Test
    fun saveIsOffUntilTheNameChanges() {
        setSettings(signedIn.copy(name = "An", savedName = "An"))

        compose.onNodeWithText("Save").assertIsNotEnabled()
    }

    @Test
    fun typingAndSaveCallBack() {
        val names = mutableListOf<String>()
        var saves = 0
        compose.setRemnaContent {
            UserSettingsScreen(
                uiState = signedIn.copy(name = "An"),
                onNameChange = { names += it },
                onSaveName = { saves++ },
            )
        }

        compose.onNodeWithContentDescription("Name").performTextReplacement("Anh")
        compose.onNodeWithText("Save").assertIsEnabled().performClick()

        assertEquals(listOf("Anh"), names)
        assertEquals(1, saves)
    }

    @Test
    fun anEmptyNameShowsThePlaceholder() {
        setSettings(signedIn)

        compose.onNodeWithText("Add your name", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun aNameThatIsTooLongSaysSoUnderTheField() {
        setSettings(signedIn.copy(name = "a".repeat(51), nameError = NameError.TooLong))

        compose.onNodeWithText("Use 50 characters or less.").assertIsDisplayed()
    }

    @Test
    fun aRefusedNameShowsTheSentenceOfTheServer() {
        setSettings(signedIn.copy(name = "An", nameError = NameError.Refused(refusedName())))

        compose.onNodeWithText("Use 1 to 50 characters.").assertIsDisplayed()
    }

    /** The shared network texts end with "tap Retry". This screen has Save, so it has its own text. */
    @Test
    fun aFailedSaveNamesTheSaveButton() {
        setSettings(signedIn.copy(name = "An", nameError = NameError.Failed))

        compose
            .onNodeWithText("Something went wrong. Check your connection, then tap Save again.")
            .assertIsDisplayed()
        compose.onNodeWithText("Save").assertIsEnabled()
    }

    // --- Sign out and Delete account ------------------------------------------------------------

    @Test
    fun signOutAsksBeforeItSignsOut() {
        var outs = 0
        compose.setRemnaContent { UserSettingsScreen(uiState = signedIn, onSignOut = { outs++ }) }

        compose.onNodeWithText("Sign out").performScrollTo().performClick()
        assertEquals(0, outs)

        compose.onNodeWithText("Sign out?").assertIsDisplayed()
        // The dialog says that nothing is lost.
        compose.onNode(hasText("Your saved items stay in your account.", substring = true)).assertIsDisplayed()

        compose.onNode(signOutInDialog).performClick()

        assertEquals(1, outs)
        compose.onNodeWithText("Sign out?").assertDoesNotExist()
    }

    @Test
    fun cancelClosesTheSignOutDialogAndStaysSignedIn() {
        var outs = 0
        compose.setRemnaContent { UserSettingsScreen(uiState = signedIn, onSignOut = { outs++ }) }

        compose.onNodeWithText("Sign out").performScrollTo().performClick()
        compose.onNodeWithText("Cancel").performClick()

        assertEquals(0, outs)
        compose.onNodeWithText("Sign out?").assertDoesNotExist()
    }

    @Test
    fun deleteAsksBeforeItDeletes() {
        var deletes = 0
        compose.setRemnaContent {
            UserSettingsScreen(uiState = signedIn, onDeleteAccount = { deletes++ })
        }

        compose.onNodeWithText("Delete account").performScrollTo().performClick()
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
            UserSettingsScreen(uiState = signedIn, onDeleteAccount = { deletes++ })
        }

        compose.onNodeWithText("Delete account").performScrollTo().performClick()
        compose.onNodeWithText("Cancel").performClick()

        assertEquals(0, deletes)
        compose.onNodeWithText("Delete your account?").assertDoesNotExist()
    }

    @Test
    fun everyActionIsOffWhileTheDeleteRuns() {
        setSettings(signedIn.copy(name = "Anh", savedName = "An", deleting = true))

        compose.onNodeWithText("Deleting your account…").performScrollTo().assertIsDisplayed().assertIsNotEnabled()
        compose.onNodeWithText("Sign out").assertIsNotEnabled()
        compose.onNodeWithText("Save").assertIsNotEnabled()
    }

    @Test
    fun aFailedDeleteSaysSoAndCanBeTriedAgain() {
        setSettings(signedIn.copy(deleteFailed = true))

        compose
            .onNodeWithText("Something went wrong. Check your connection, then tap Delete account again.")
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithText("Delete account").performScrollTo().assertIsEnabled()
    }

    @Test
    fun everythingCanBeReachedOnANarrowPhoneAtLargeText() {
        setSettings(
            UserSettingsUiState(
                email = "a.very.long.name.for.an.email.address@a-long-company-name.example.com",
                hasPassword = true,
                hasGoogle = true,
                name = "An",
                nameError = NameError.Failed,
                deleteFailed = true,
            ),
            size = Screen.Compact,
            fontScale = LARGE_FONT_SCALE,
        )

        compose.onNodeWithText("Save", useUnmergedTree = true).performScrollTo().assertIsDisplayed().assertTextNotCut()
        compose.onNodeWithText("Google and email").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Sign out", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
            .assertTextNotCut()
        compose.onNodeWithText("Delete account", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
            .assertTextNotCut()
    }

    /** Only the font size: a dialog is its own window, so the forced screen size does not reach it. */
    @Test
    fun theDialogButtonsStayOnScreenAtLargeText() {
        setSettings(signedIn, fontScale = LARGE_FONT_SCALE)

        compose.onNodeWithText("Delete account").performScrollTo().performClick()

        compose.onNodeWithText("Cancel").assertIsDisplayed()
        compose.onNode(confirmInDialog).assertIsDisplayed()
    }

    @Test
    fun theSignOutDialogButtonsStayOnScreenAtLargeText() {
        setSettings(signedIn, fontScale = LARGE_FONT_SCALE)

        compose.onNodeWithText("Sign out").performScrollTo().performClick()

        compose.onNodeWithText("Cancel").assertIsDisplayed()
        compose.onNode(signOutInDialog).assertIsDisplayed()
    }

    private fun refusedName() = DomainError.Api(
        status = 400,
        code = "INVALID_DISPLAY_NAME",
        message = "The name is not valid.",
        fieldErrors = mapOf("displayName" to "Use 1 to 50 characters."),
    )

    private fun setSettings(uiState: UserSettingsUiState, size: DpSize = Screen.Default, fontScale: Float = 1f) =
        compose.setRemnaContent(size = size, fontScale = fontScale) {
            UserSettingsScreen(uiState = uiState)
        }
}
