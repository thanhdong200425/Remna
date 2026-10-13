package com.dong.remna.navigation

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.dong.remna.core.designsystem.components.RemnaNavTab
import com.dong.remna.feature.library.ui.navigation.CalendarItemDetail
import com.dong.remna.feature.library.ui.navigation.Home
import com.dong.remna.feature.library.ui.navigation.Library
import com.dong.remna.feature.profile.ui.navigation.Profile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What a tap on a tab of the nav bar does to the back stack. */
class TabBackStackTest {

    private val backStack = NavBackStack<NavKey>(Home)

    @Test
    fun `Library and Profile open directly on Home`() {
        backStack.openTab(RemnaNavTab.Library)
        assertEquals(listOf(Home, Library(focusSearch = false)), backStack.toList())

        backStack.openTab(RemnaNavTab.Profile)
        assertEquals(listOf(Home, Profile), backStack.toList())
    }

    @Test
    fun `Home removes everything above it`() {
        backStack.openTab(RemnaNavTab.Profile)

        backStack.openTab(RemnaNavTab.Home)

        assertEquals(listOf<NavKey>(Home), backStack.toList())
    }

    /** A tab is replaced, not repeated, so Back never shows the same tab twice. */
    @Test
    fun `a tab that is opened twice is on the stack once`() {
        backStack.openTab(RemnaNavTab.Profile)
        backStack.openTab(RemnaNavTab.Profile)

        assertEquals(listOf(Home, Profile), backStack.toList())
    }

    @Test
    fun `a tab also removes a screen that was opened from another tab`() {
        backStack.openTab(RemnaNavTab.Library)
        backStack.add(CalendarItemDetail("item_1"))

        backStack.openTab(RemnaNavTab.Profile)

        assertEquals(listOf(Home, Profile), backStack.toList())
    }

    /** `RemnaNavDisplay` shows the nav bar only while the screen on top has a tab. */
    @Test
    fun `only the three tab screens have a tab`() {
        assertEquals(RemnaNavTab.Home, Home.navTab())
        assertEquals(RemnaNavTab.Library, Library(focusSearch = true).navTab())
        assertEquals(RemnaNavTab.Profile, Profile.navTab())
        assertNull(CalendarItemDetail("item_1").navTab())
    }
}
