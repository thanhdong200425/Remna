package com.dong.remna.navigation

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.dong.remna.core.common.LibraryFilter
import com.dong.remna.core.designsystem.components.RemnaNavTab
import com.dong.remna.feature.library.ui.navigation.CalendarItemDetail
import com.dong.remna.feature.library.ui.navigation.Home
import com.dong.remna.feature.library.ui.navigation.Library
import com.dong.remna.feature.profile.ui.navigation.Feedback
import com.dong.remna.feature.profile.ui.navigation.Profile
import com.dong.remna.feature.profile.ui.navigation.UserSettings
import com.dong.remna.feature.subscription.ui.navigation.Paywall
import kotlinx.serialization.json.Json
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

    /** A Library tile of Home opens the list on its own chip, directly on Home like the tab. */
    @Test
    fun `a Library tile opens the list with its filter, and All is the Library tab`() {
        backStack.openLibrary(LibraryFilter.Task)
        assertEquals(listOf(Home, Library(filter = LibraryFilter.Task)), backStack.toList())

        // Another tile replaces the list. It does not put a second list behind Back.
        backStack.openLibrary(LibraryFilter.All)
        assertEquals(listOf(Home, Library(focusSearch = false)), backStack.toList())
    }

    /** The back stack is saved as text when Android stops the app, so the key must keep its filter. */
    @Test
    fun `a Library key keeps its filter when it is saved and read again`() {
        val key = Library(focusSearch = true, filter = LibraryFilter.Reminder)

        val saved = Json.encodeToString(Library.serializer(), key)

        assertEquals(key, Json.decodeFromString(Library.serializer(), saved))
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

    /** The screens that open from the Profile tab have a back arrow or a close button, and no bar. */
    @Test
    fun `User settings, Help and feedback, and the paywall have no tab`() {
        assertNull(UserSettings.navTab())
        assertNull(Feedback.navTab())
        assertNull(Paywall.navTab())
    }

    /** A tab removes them too, like every other screen above Home. */
    @Test
    fun `a tab removes User settings and the paywall`() {
        backStack.openTab(RemnaNavTab.Profile)
        backStack.add(UserSettings)
        backStack.add(Paywall)

        backStack.openTab(RemnaNavTab.Library)

        assertEquals(listOf(Home, Library(focusSearch = false)), backStack.toList())
    }
}
