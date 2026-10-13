package com.dong.remna.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.dong.remna.feature.library.ui.navigation.CalendarItemDetail
import com.dong.remna.feature.library.ui.navigation.Home
import com.dong.remna.feature.library.ui.navigation.Library
import com.dong.remna.feature.profile.ui.navigation.Profile
import com.dong.remna.support.setRemnaContent
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * The one nav bar that `RemnaNavDisplay` draws above its screens.
 *
 * The screens here are one line of text each. The back stack, the `NavDisplay`, the blur source
 * and [TabNavBar] are the real ones, placed as `RemnaNavDisplay` places them.
 */
class TabNavBarTest {

    @get:Rule
    val compose = createComposeRule()

    private val backStack = NavBackStack<NavKey>(Home)
    private var scans = 0

    @Test
    fun aTapOnATabOpensItsScreenAndTheSameBarMarksIt() {
        setDisplay()

        compose.onNodeWithContentDescription("Library").performClick()

        compose.onNodeWithText("Library screen").assertIsDisplayed()
        compose.onNodeWithContentDescription("Library").assertIsSelected()
        assertEquals(listOf(Home, Library(focusSearch = false)), backStack.toList())

        compose.onNodeWithContentDescription("Home").performClick()

        compose.onNodeWithText("Home screen").assertIsDisplayed()
        compose.onNodeWithContentDescription("Home").assertIsSelected()
        assertEquals(listOf<NavKey>(Home), backStack.toList())
    }

    @Test
    fun theBarLeavesOnAScreenThatIsNotATabAndComesBackAfterIt() {
        setDisplay()
        compose.onNodeWithContentDescription("Profile").performClick()

        compose.runOnUiThread { backStack.add(CalendarItemDetail("item_1")) }

        compose.onNodeWithText("Item screen").assertIsDisplayed()
        compose.onNodeWithContentDescription("Profile").assertDoesNotExist()
        compose.onNodeWithContentDescription("Choose a screenshot").assertDoesNotExist()

        compose.runOnUiThread { backStack.removeAt(backStack.lastIndex) }

        compose.onNodeWithContentDescription("Profile").assertIsDisplayed().assertIsSelected()
    }

    @Test
    fun theScreenshotButtonCallsBack() {
        setDisplay()

        compose.onNodeWithContentDescription("Choose a screenshot").performClick()

        assertEquals(1, scans)
    }

    private fun setDisplay() = compose.setRemnaContent {
        val hazeState = rememberHazeState()
        Box(Modifier.fillMaxSize()) {
            NavDisplay(
                backStack = backStack,
                modifier = Modifier.fillMaxSize().hazeSource(hazeState),
                entryProvider = entryProvider<NavKey> {
                    entry<Home> { Text("Home screen") }
                    entry<Library> { Text("Library screen") }
                    entry<Profile> { Text("Profile screen") }
                    entry<CalendarItemDetail> { Text("Item screen") }
                },
            )
            TabNavBar(backStack = backStack, hazeState = hazeState, onScanClick = { scans++ })
        }
    }
}
