package com.dong.remna.components

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import com.dong.remna.core.designsystem.components.RemnaFloatingNavBar
import com.dong.remna.core.designsystem.components.RemnaNavTab
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * The nav bar's tabs and its screenshot button: their spoken names, their callbacks, and what
 * happens when the tabs do not fit.
 *
 * A tab shows its label, but the label is not in the semantics tree. The tab's content description
 * has the same name, so these tests find a tab by its content description.
 */
class RemnaFloatingNavBarTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun everyTargetKeepsItsSpokenName() {
        compose.setRemnaContent { RemnaFloatingNavBar(RemnaNavTab.Home, {}, {}) }

        compose.onNodeWithContentDescription("Home").assertIsDisplayed()
        compose.onNodeWithContentDescription("Library").assertIsDisplayed()
        compose.onNodeWithContentDescription("Profile").assertIsDisplayed()
        compose.onNodeWithContentDescription("Choose a screenshot").assertIsDisplayed()
    }

    @Test
    fun theActiveTabIsTheOneMarkedSelected() {
        compose.setRemnaContent { RemnaFloatingNavBar(RemnaNavTab.Library, {}, {}) }

        compose.onNodeWithContentDescription("Library").assertIsSelected()
        compose.onNodeWithContentDescription("Home").assertIsNotSelected()
        compose.onNodeWithContentDescription("Profile").assertIsNotSelected()
    }

    /** The active tab calls nothing: its screen is already showing. */
    @Test
    fun everyTabButTheActiveOneCallsBackWithItself() {
        val tabs = mutableListOf<RemnaNavTab>()
        var scan = 0
        compose.setRemnaContent {
            RemnaFloatingNavBar(RemnaNavTab.Home, { tabs += it }, { scan++ })
        }

        compose.onNodeWithContentDescription("Home").performClick()
        compose.onNodeWithContentDescription("Library").performClick()
        compose.onNodeWithContentDescription("Profile").performClick()
        compose.onNodeWithContentDescription("Choose a screenshot").performClick()

        assertEquals(listOf(RemnaNavTab.Library, RemnaNavTab.Profile), tabs)
        assertEquals(1, scan)
    }

    /** At the default font size nothing scrolls: the three tabs and the button fit in 320dp. */
    @Test
    fun theWholeBarFitsOnANarrowPhone() {
        compose.setRemnaContent(size = Screen.Compact) {
            RemnaFloatingNavBar(RemnaNavTab.Home, {}, {})
        }

        ALL_TARGETS.forEach { assertShowsInFull(it) }
    }

    /**
     * The labels grow with the font, so at this size the tabs may fit or may scroll. The test
     * passes in both cases. It checks only that the user can get to every tab.
     */
    @Test
    fun everyTabCanBeReachedAtTheLargeFontSize() {
        compose.setRemnaContent(size = Screen.Compact, fontScale = LARGE_FONT_SCALE) {
            RemnaFloatingNavBar(RemnaNavTab.Home, {}, {})
        }

        TABS.forEach { tab ->
            compose.onNodeWithContentDescription(tab).performScrollTo()
            assertShowsInFull(tab)
        }
        assertShowsInFull(SCAN)
    }

    @Test
    fun theTabsScrollAndTheButtonStaysWhenTheTabsDoNotFit() {
        compose.setRemnaContent(size = Screen.Compact, fontScale = LARGEST_FONT_SCALE) {
            RemnaFloatingNavBar(RemnaNavTab.Home, {}, {})
        }
        val scanBefore = compose.onNodeWithContentDescription(SCAN).getUnclippedBoundsInRoot()

        assertShowsInFull("Home")
        assertShowsInFull(SCAN)
        assertTrue("Profile fits, so this test checks nothing", hiddenWidthOf("Profile") > 1.dp)

        // A real swipe on the capsule, as the user does it. Library shows in full here, and its
        // width is more than the distance the tabs can scroll.
        compose.onNodeWithContentDescription("Library").performTouchInput { swipeLeft() }

        assertShowsInFull("Profile")
        assertEquals(scanBefore, compose.onNodeWithContentDescription(SCAN).getUnclippedBoundsInRoot())
    }

    /** Every screen draws its own bar. A bar that starts at its first tab would hide Profile. */
    @Test
    fun aNewBarShowsItsActiveTabWhenTheTabsDoNotFit() {
        compose.setRemnaContent(size = Screen.Compact, fontScale = LARGEST_FONT_SCALE) {
            RemnaFloatingNavBar(RemnaNavTab.Profile, {}, {})
        }

        assertShowsInFull("Profile")
        assertTrue("Home fits, so this test checks nothing", hiddenWidthOf("Home") > 1.dp)
    }

    private fun assertShowsInFull(description: String) {
        val hidden = hiddenWidthOf(description)
        assertTrue("$description has $hidden out of view", hidden < 1.dp)
    }

    /**
     * How much of a node's width the capsule cuts off. `assertIsDisplayed` cannot tell: it also
     * passes for a node that shows only in part.
     */
    private fun hiddenWidthOf(description: String): Dp {
        val node = compose.onNodeWithContentDescription(description)
        return node.getUnclippedBoundsInRoot().width - node.getBoundsInRoot().width
    }

    private companion object {
        const val SCAN = "Choose a screenshot"
        val TABS = listOf("Home", "Library", "Profile")
        val ALL_TARGETS = TABS + SCAN

        /** Android's largest font size setting. The three labels do not fit in 320dp at this size. */
        const val LARGEST_FONT_SCALE = 2f
    }
}
