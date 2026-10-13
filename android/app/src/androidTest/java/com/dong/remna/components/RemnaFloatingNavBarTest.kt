package com.dong.remna.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import com.dong.remna.core.designsystem.components.RemnaFloatingNavBar
import com.dong.remna.core.designsystem.components.RemnaNavTab
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * The nav bar's tabs and its screenshot button: their spoken names, their callbacks, the wide
 * active tab, and what happens when the tabs do not fit.
 *
 * Only the active tab shows its label, and no label is in the semantics tree. Every tab has its
 * name as content description, so these tests find a tab by that. They see the label through the
 * tab's width: the active tab is twice as wide, to make room for it.
 */
class RemnaFloatingNavBarTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun everyTargetKeepsItsSpokenName() {
        compose.setRemnaContent { RemnaFloatingNavBar(RemnaNavTab.Home, {}, {}) }

        ALL_TARGETS.forEach { compose.onNodeWithContentDescription(it).assertIsDisplayed() }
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
        compose.onNodeWithContentDescription(SCAN).performClick()

        assertEquals(listOf(RemnaNavTab.Library, RemnaNavTab.Profile), tabs)
        assertEquals(1, scan)
    }

    @Test
    fun theActiveTabIsTwiceAsWideAsTheOthers() {
        compose.setRemnaContent { RemnaFloatingNavBar(RemnaNavTab.Library, {}, {}) }

        assertWidth("Home", TAB_WIDTH)
        assertWidth("Library", ACTIVE_TAB_WIDTH)
        assertWidth("Profile", TAB_WIDTH)
    }

    /** One bar stays on screen while the tab changes. This is the state its animation ends in. */
    @Test
    fun aTabChangeMovesTheWideTab() {
        var active by mutableStateOf(RemnaNavTab.Home)
        compose.setRemnaContent { RemnaFloatingNavBar(active, { active = it }, {}) }

        compose.onNodeWithContentDescription("Profile").performClick()

        compose.onNodeWithContentDescription("Profile").assertIsSelected()
        assertWidth("Home", TAB_WIDTH)
        assertWidth("Profile", ACTIVE_TAB_WIDTH)
    }

    @Test
    fun theWholeBarFitsOnANarrowPhone() {
        compose.setRemnaContent(size = Screen.Compact) { RemnaFloatingNavBar(RemnaNavTab.Home, {}, {}) }

        ALL_TARGETS.forEach { assertShowsInFull(it) }
    }

    /** A tab has a fixed width. A larger font makes the bar taller, not wider. */
    @Test
    fun theWholeBarFitsOnANarrowPhoneAtTheLargestFontSize() {
        compose.setRemnaContent(size = Screen.Compact, fontScale = LARGEST_FONT_SCALE) {
            RemnaFloatingNavBar(RemnaNavTab.Library, {}, {})
        }

        ALL_TARGETS.forEach { assertShowsInFull(it) }
    }

    @Test
    fun theTabsScrollAndTheButtonStaysWhenTheTabsDoNotFit() {
        compose.setRemnaContent(size = TOO_NARROW) { RemnaFloatingNavBar(RemnaNavTab.Home, {}, {}) }
        val scanBefore = compose.onNodeWithContentDescription(SCAN).getUnclippedBoundsInRoot()

        assertShowsInFull("Home")
        assertShowsInFull(SCAN)
        assertTrue("Profile fits, so this test checks nothing", hiddenWidthOf("Profile") > 1.dp)

        // A real swipe on the pill, as the user does it. The pill is the one node that scrolls.
        compose.onNode(hasScrollAction()).performTouchInput { swipeLeft() }

        assertShowsInFull("Profile")
        assertEquals(scanBefore, compose.onNodeWithContentDescription(SCAN).getUnclippedBoundsInRoot())
    }

    @Test
    fun theBarStartsWithItsActiveTabInViewWhenTheTabsDoNotFit() {
        compose.setRemnaContent(size = TOO_NARROW) { RemnaFloatingNavBar(RemnaNavTab.Profile, {}, {}) }

        assertShowsInFull("Profile")
        assertTrue("Home fits, so this test checks nothing", hiddenWidthOf("Home") > 1.dp)
    }

    @Test
    fun aTabThatBecomesActiveScrollsIntoViewWhenTheTabsDoNotFit() {
        var active by mutableStateOf(RemnaNavTab.Home)
        compose.setRemnaContent(size = TOO_NARROW) { RemnaFloatingNavBar(active, {}, {}) }

        active = RemnaNavTab.Profile

        assertShowsInFull("Profile")
    }

    private fun assertWidth(description: String, expected: Dp) {
        val width = compose.onNodeWithContentDescription(description).getUnclippedBoundsInRoot().width
        assertEquals("the width of $description", expected.value, width.value, 1f)
    }

    private fun assertShowsInFull(description: String) {
        val hidden = hiddenWidthOf(description)
        assertTrue("$description has $hidden out of view", hidden < 1.dp)
    }

    /**
     * How much of a node's width the pill cuts off. `assertIsDisplayed` cannot tell: it also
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

        val TAB_WIDTH = 48.dp
        val ACTIVE_TAB_WIDTH = 96.dp

        /** Android's largest font size setting. */
        const val LARGEST_FONT_SCALE = 2f

        /**
         * Narrower than the bar, which needs 312dp with its side margins. No phone is this
         * narrow: the tabs scroll only when the bar gets a fourth tab. This size shows that the
         * scroll works before that day.
         */
        val TOO_NARROW = DpSize(260.dp, 640.dp)
    }
}
