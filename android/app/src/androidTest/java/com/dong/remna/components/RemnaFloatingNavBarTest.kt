package com.dong.remna.components

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.dong.remna.core.designsystem.components.RemnaFloatingNavBar
import com.dong.remna.core.designsystem.components.RemnaNavTab
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * The nav bar dropped its text labels when it became a capsule, so the only thing left for a screen
 * reader is the content description. These tests are what keeps that from being lost.
 */
class RemnaFloatingNavBarTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun everyTargetKeepsItsSpokenName() {
        compose.setRemnaContent { RemnaFloatingNavBar(RemnaNavTab.Home, {}, {}, {}, {}) }

        compose.onNodeWithContentDescription("Home").assertIsDisplayed()
        compose.onNodeWithContentDescription("Library").assertIsDisplayed()
        compose.onNodeWithContentDescription("Profile").assertIsDisplayed()
        compose.onNodeWithContentDescription("Choose a screenshot").assertIsDisplayed()
    }

    @Test
    fun theActiveTabIsTheOneMarkedSelected() {
        compose.setRemnaContent { RemnaFloatingNavBar(RemnaNavTab.Library, {}, {}, {}, {}) }

        compose.onNodeWithContentDescription("Library").assertIsSelected()
        compose.onNodeWithContentDescription("Home").assertIsNotSelected()
        compose.onNodeWithContentDescription("Profile").assertIsNotSelected()
    }

    @Test
    fun theProfileTabIsMarkedSelectedOnTheProfileScreen() {
        compose.setRemnaContent { RemnaFloatingNavBar(RemnaNavTab.Profile, {}, {}, {}, {}) }

        compose.onNodeWithContentDescription("Profile").assertIsSelected()
        compose.onNodeWithContentDescription("Home").assertIsNotSelected()
        compose.onNodeWithContentDescription("Library").assertIsNotSelected()
    }

    @Test
    fun eachTargetCallsItsOwnHandler() {
        var home = 0
        var library = 0
        var profile = 0
        var scan = 0
        compose.setRemnaContent {
            RemnaFloatingNavBar(RemnaNavTab.Home, { home++ }, { library++ }, { profile++ }, { scan++ })
        }

        compose.onNodeWithContentDescription("Home").performClick()
        compose.onNodeWithContentDescription("Library").performClick()
        compose.onNodeWithContentDescription("Profile").performClick()
        compose.onNodeWithContentDescription("Choose a screenshot").performClick()

        assertEquals(1, home)
        assertEquals(1, library)
        assertEquals(1, profile)
        assertEquals(1, scan)
    }

    @Test
    fun theWholeBarFitsOnANarrowPhone() {
        compose.setRemnaContent(size = Screen.Compact) {
            RemnaFloatingNavBar(RemnaNavTab.Home, {}, {}, {}, {})
        }

        compose.onNodeWithContentDescription("Home").assertIsDisplayed()
        compose.onNodeWithContentDescription("Profile").assertIsDisplayed()
        compose.onNodeWithContentDescription("Choose a screenshot").assertIsDisplayed()
    }

    /** Icon-only, so a larger font must not move anything — this is the test that proves it. */
    @Test
    fun theWholeBarFitsAtTheLargeFontSize() {
        compose.setRemnaContent(size = Screen.Compact, fontScale = LARGE_FONT_SCALE) {
            RemnaFloatingNavBar(RemnaNavTab.Home, {}, {}, {}, {})
        }

        compose.onNodeWithContentDescription("Home").assertIsDisplayed()
        compose.onNodeWithContentDescription("Profile").assertIsDisplayed()
        compose.onNodeWithContentDescription("Choose a screenshot").assertIsDisplayed()
    }
}
