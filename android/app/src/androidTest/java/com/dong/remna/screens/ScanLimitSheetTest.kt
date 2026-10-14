@file:OptIn(ExperimentalTime::class)

package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.dong.remna.core.domain.usage.Plan
import com.dong.remna.core.domain.usage.ScanUsage
import com.dong.remna.core.ui.scanResetLabel
import com.dong.remna.feature.subscription.ui.ScanLimitCause
import com.dong.remna.feature.subscription.ui.ScanLimitContent
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.assertTextNotCut
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** The sheet for a user with no scan left this week. New on 2026-10-14. */
class ScanLimitSheetTest {

    @get:Rule
    val compose = createComposeRule()

    private val resetsAt = Instant.parse("2026-10-19T00:00:00Z")
    private val free = ScanUsage(plan = Plan.Free, used = 3, limit = 3, resetsAt = resetsAt)

    /** The emulator can be in any zone, so the test builds the day and the time the same way. */
    private val reset = scanResetLabel(resetsAt)

    @Test
    fun theSheetSaysTheLimitTheResetDayAndThatNothingWasSaved() {
        compose.setRemnaContent { ScanLimitContent(usage = free, cause = ScanLimitCause.Screenshot) }

        compose.onNodeWithText("You used all 3 scans this week.").assertIsDisplayed()
        compose.onNodeWithText("New scans on $reset. Your screenshot was not saved.").assertIsDisplayed()
        compose.onNodeWithText("See Remnas Pro").assertIsDisplayed()
        compose.onNodeWithText("Not now").assertIsDisplayed()
    }

    /** After a blocked kind switch the screenshot and its draft are still saved. */
    @Test
    fun aBlockedSwitchSaysThatTheDraftDidNotChange() {
        compose.setRemnaContent { ScanLimitContent(usage = free, cause = ScanLimitCause.KindSwitch) }

        compose.onNodeWithText("New scans on $reset. Your draft did not change.").assertIsDisplayed()
        compose.onNodeWithText("Your screenshot was not saved.", substring = true).assertDoesNotExist()
    }

    @Test
    fun bothButtonsCallBack() {
        val taps = mutableListOf<String>()
        compose.setRemnaContent {
            ScanLimitContent(
                usage = free,
                cause = ScanLimitCause.Screenshot,
                onSeePro = { taps += "pro" },
                onDismiss = { taps += "dismiss" },
            )
        }

        compose.onNodeWithText("See Remnas Pro").performClick()
        compose.onNodeWithText("Not now").performClick()

        assertEquals(listOf("pro", "dismiss"), taps)
    }

    /** There is no larger plan to offer to a Pro user. */
    @Test
    fun aProUserGetsOnlyOk() {
        var dismissals = 0
        compose.setRemnaContent {
            ScanLimitContent(
                usage = free.copy(plan = Plan.Pro, used = 30, limit = 30),
                cause = ScanLimitCause.Screenshot,
                onDismiss = { dismissals++ },
            )
        }

        compose.onNodeWithText("You used all 30 scans this week.").assertIsDisplayed()
        compose.onNodeWithText("See Remnas Pro").assertDoesNotExist()
        compose.onNodeWithText("Not now").assertDoesNotExist()
        compose.onNodeWithText("OK").performClick()

        assertEquals(1, dismissals)
    }

    /** The app could not load the numbers. The sheet then names no number and no day. */
    @Test
    fun withNoUsageTheSheetNamesNoNumberAndNoDay() {
        compose.setRemnaContent { ScanLimitContent(usage = null, cause = ScanLimitCause.Screenshot) }

        compose.onNodeWithText("You used all your scans this week.").assertIsDisplayed()
        compose.onNodeWithText("Your screenshot was not saved.").assertIsDisplayed()
        compose.onNodeWithText("See Remnas Pro").assertIsDisplayed()
    }

    @Test
    fun withNoUsageABlockedSwitchStillSaysThatTheDraftDidNotChange() {
        compose.setRemnaContent { ScanLimitContent(usage = null, cause = ScanLimitCause.KindSwitch) }

        compose.onNodeWithText("Your draft did not change.").assertIsDisplayed()
    }

    @Test
    fun noTextIsCutOnANarrowPhoneAtLargeText() {
        compose.setRemnaContent(size = Screen.Compact, fontScale = LARGE_FONT_SCALE) {
            ScanLimitContent(usage = free, cause = ScanLimitCause.Screenshot)
        }

        compose.onNodeWithText("You used all 3 scans this week.").assertIsDisplayed()
        compose.onNodeWithText("New scans on $reset. Your screenshot was not saved.").assertIsDisplayed()
        compose.onNodeWithText("See Remnas Pro", useUnmergedTree = true).assertIsDisplayed().assertTextNotCut()
        compose.onNodeWithText("Not now", useUnmergedTree = true).assertIsDisplayed().assertTextNotCut()
    }
}
