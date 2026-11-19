@file:OptIn(ExperimentalTime::class)

package com.dong.remna.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.DpSize
import com.dong.remna.core.designsystem.components.RemnaFloatingNavBar
import com.dong.remna.core.designsystem.components.RemnaNavTab
import com.dong.remna.core.domain.language.AppLanguage
import com.dong.remna.core.domain.usage.Plan
import com.dong.remna.core.domain.usage.ScanUsage
import com.dong.remna.core.ui.scanResetLabel
import com.dong.remna.feature.profile.ui.ProfileScreen
import com.dong.remna.feature.profile.ui.ProfileUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.assertTextNotCut
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * The Profile tab since 2026-10-14: the account, the Pro banner, the scan usage and the rows.
 * Sign out and Delete account are tested in `UserSettingsScreenTest`.
 */
class ProfileScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val resetsAt = Instant.parse("2026-10-19T00:00:00Z")
    private val free = ScanUsage(plan = Plan.Free, used = 1, limit = 3, resetsAt = resetsAt)
    private val pro = ScanUsage(plan = Plan.Pro, used = 12, limit = 30, resetsAt = resetsAt)
    private val signedIn = ProfileUiState(email = "an@example.com", usage = free)

    @Test
    fun theAccountTheUsageAndEveryRowAreOnScreen() {
        setProfile(signedIn.copy(displayName = "An"))

        compose.onNodeWithText("Profile").assertIsDisplayed()
        compose.onNodeWithText("An").assertIsDisplayed()
        compose.onNodeWithText("an@example.com").assertIsDisplayed()
        compose.onNodeWithText("2 of 3 scans left this week").assertIsDisplayed()
        // The emulator can be in any zone, so the test builds the day and the time the same way.
        compose.onNodeWithText("New scans on ${scanResetLabel(resetsAt)}").assertIsDisplayed()
        listOf(
            "User settings",
            "Language",
            "Subscription",
            "Help & feedback",
            "Leave a review",
            "Privacy policy",
            "Terms",
        ).forEach { row ->
            compose.onNodeWithText(row).performScrollTo().assertIsDisplayed()
        }
    }

    /** Sign out and Delete account moved to User settings. */
    @Test
    fun signOutAndDeleteAccountAreNotOnThisScreen() {
        setProfile(signedIn)

        compose.onNodeWithText("Sign out").assertDoesNotExist()
        compose.onNodeWithText("Delete account").assertDoesNotExist()
    }

    /** Profile is a tab: the user leaves it with the nav bar, so it has no back arrow. */
    @Test
    fun theScreenHasNoBackArrow() {
        setProfile(signedIn)

        compose.onNodeWithContentDescription("Go back").assertDoesNotExist()
    }

    @Test
    fun theFreePlanShowsTheProBannerAndTheWordFree() {
        setProfile(signedIn)

        compose.onNodeWithText("Remnas Pro").assertIsDisplayed()
        compose.onNodeWithText("30 scans every week.").assertIsDisplayed()
        compose.onNodeWithText("See plans").assertIsDisplayed()
        compose.onNode(hasText("Subscription") and hasText("Free")).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun theProPlanHasNoBannerAndShowsTheWordPro() {
        setProfile(signedIn.copy(usage = pro))

        compose.onNodeWithText("See plans").assertDoesNotExist()
        compose.onNodeWithText("18 of 30 scans left this week").assertIsDisplayed()
        compose.onNode(hasText("Subscription") and hasText("Pro")).performScrollTo().assertIsDisplayed()
    }

    /** Before the first load the plan is not known, so nothing says Free or Pro. */
    @Test
    fun withNoUsageThereIsNoBannerNoUsageCardAndNoPlan() {
        setProfile(ProfileUiState(email = "an@example.com"))

        compose.onNodeWithText("an@example.com").assertIsDisplayed()
        compose.onNodeWithText("See plans").assertDoesNotExist()
        compose.onNode(hasText("scans left this week", substring = true)).assertDoesNotExist()
        compose.onNodeWithText("Free").assertDoesNotExist()
        compose.onNodeWithText("Subscription").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun everyRowAndTheBannerCallBack() {
        val taps = mutableListOf<String>()
        compose.setRemnaContent {
            ProfileScreen(
                uiState = signedIn,
                onOpenSettings = { taps += "settings" },
                onOpenSubscription = { taps += "subscription" },
                onOpenFeedback = { taps += "feedback" },
                onLeaveReview = { taps += "review" },
                onOpenPaywall = { taps += "paywall" },
                onOpenPrivacy = { taps += "privacy" },
                onOpenTerms = { taps += "terms" },
            )
        }

        compose.onNodeWithText("See plans").performScrollTo().performClick()
        compose.onNodeWithText("User settings").performScrollTo().performClick()
        compose.onNodeWithText("Subscription").performScrollTo().performClick()
        compose.onNodeWithText("Help & feedback").performScrollTo().performClick()
        compose.onNodeWithText("Leave a review").performScrollTo().performClick()
        compose.onNodeWithText("Privacy policy").performScrollTo().performClick()
        compose.onNodeWithText("Terms").performScrollTo().performClick()

        assertEquals(listOf("paywall", "settings", "subscription", "feedback", "review", "privacy", "terms"), taps)
    }

    /** The row shows the language of the configuration, and opens a sheet with both languages. */
    @Test
    fun theLanguageRowShowsTheLanguageAndOpensTheSheet() {
        val picked = mutableListOf<AppLanguage>()
        compose.setRemnaContent { ProfileScreen(uiState = signedIn, onPickLanguage = { picked += it }) }

        compose.onNode(hasText("Language") and hasText("English")).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Language").performScrollTo().performClick()
        compose.waitForIdle()

        compose.onNodeWithText("App language").assertIsDisplayed()
        compose.onNodeWithText("Tiếng Việt").assertIsDisplayed().performClick()
        compose.waitForIdle()

        assertEquals(listOf(AppLanguage.Vietnamese), picked)
        compose.onNodeWithText("App language").assertDoesNotExist()
    }

    /** The texts of this change in Vietnamese. The language name stays in its own language. */
    @Test
    fun aVietnamesePhoneShowsNgonNguAndTiengViet() {
        compose.setRemnaContent(locale = "vi") { ProfileScreen(uiState = signedIn) }

        compose.onNode(hasText("Ngôn ngữ") and hasText("Tiếng Việt")).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun aLinkThatNoAppCanOpenSaysSo() {
        compose.setRemnaContent { ProfileScreen(uiState = signedIn, linkFailed = true) }

        compose.onNodeWithText("No app on this phone can open this.").performScrollTo().assertIsDisplayed()
    }

    /**
     * The nav bar floats over the screen. `assertIsDisplayed` is true also for a node that is
     * under the bar, so this test compares the two positions after a scroll to the last row.
     *
     * `RemnaNavDisplay` draws the bar over the screen. This test does the same.
     */
    @Test
    fun theLastRowEndsAboveTheNavBar() {
        compose.setRemnaContent(size = Screen.Compact, fontScale = LARGE_FONT_SCALE) {
            Box {
                ProfileScreen(uiState = signedIn.copy(displayName = "An"), linkFailed = true)
                RemnaFloatingNavBar(RemnaNavTab.Profile, {}, {}, Modifier.align(Alignment.BottomCenter))
            }
        }

        // `performScrollTo` stops when the row is in view, which can be under the bar. The swipe
        // goes to the end of the screen, like a user does.
        val last = compose.onNodeWithText("No app on this phone can open this.").performScrollTo()
        compose.onRoot().performTouchInput { swipeUp() }
        compose.waitForIdle()
        val lastBottom = last.getUnclippedBoundsInRoot().bottom
        val barTop = compose.onNodeWithContentDescription("Profile").getUnclippedBoundsInRoot().top

        assertTrue("The last row ($lastBottom) is under the nav bar ($barTop)", lastBottom <= barTop)
    }

    @Test
    fun noTextIsCutOnANarrowPhoneAtLargeText() {
        setProfile(
            ProfileUiState(
                email = "a.very.long.name.for.an.email.address@a-long-company-name.example.com",
                displayName = "A name that is as long as the server allows it to be",
                usage = free,
            ),
            size = Screen.Compact,
            fontScale = LARGE_FONT_SCALE,
        )

        // The one-line labels: a button, and the value at the end of a row.
        compose.onNodeWithText("See plans", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
            .assertTextNotCut()
        compose.onNodeWithText("Free", useUnmergedTree = true).performScrollTo().assertIsDisplayed().assertTextNotCut()
        listOf(
            "User settings",
            "Language",
            "Subscription",
            "Help & feedback",
            "Leave a review",
            "Privacy policy",
            "Terms",
        ).forEach { row ->
            compose.onNodeWithText(row).performScrollTo().assertIsDisplayed()
        }
        // The long texts go to a second line. They are still whole.
        compose.onNodeWithText("2 of 3 scans left this week").performScrollTo().assertIsDisplayed()
        compose.onNode(hasText("a.very.long.name", substring = true)).performScrollTo().assertIsDisplayed()
    }

    private fun setProfile(uiState: ProfileUiState, size: DpSize = Screen.Default, fontScale: Float = 1f) =
        compose.setRemnaContent(size = size, fontScale = fontScale) {
            ProfileScreen(uiState = uiState)
        }
}
