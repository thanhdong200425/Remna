package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.DpSize
import com.dong.remna.core.common.LibraryFilter
import com.dong.remna.core.common.LibraryGroup
import com.dong.remna.core.common.LibraryGroupLabel
import com.dong.remna.core.designsystem.components.RemnaNavTab
import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.feature.library.ui.SavedItemPreviews
import com.dong.remna.feature.library.ui.list.LibraryScreen
import com.dong.remna.feature.library.ui.list.LibraryUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.assertTextNotCut
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class LibraryScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val groups = listOf(
        LibraryGroup(LibraryGroupLabel.ThisWeek, listOf(SavedItemPreviews.event)),
        LibraryGroup(LibraryGroupLabel.Earlier, listOf(SavedItemPreviews.word)),
    )

    @Test
    fun eachGroupRendersUnderItsOwnHeading() {
        setLibrary(LibraryUiState(groups = groups, savedCount = 2, loading = false))

        compose.onNodeWithText("THIS WEEK").assertIsDisplayed()
        compose.onNodeWithText("EARLIER").assertIsDisplayed()
        compose.onNode(hasContentDescription("Event: Team planning", substring = true)).assertIsDisplayed()
    }

    @Test
    fun theSearchFieldReportsWhatWasTyped() {
        val typed = mutableListOf<String>()
        compose.setRemnaContent {
            LibraryScreen(
                uiState = LibraryUiState(groups = groups, savedCount = 2, loading = false),
                onQueryChange = { typed += it },
            )
        }

        compose.onNodeWithContentDescription("Search saved items").performTextInput("ub")

        assertEquals(listOf("ub"), typed)
    }

    @Test
    fun theFilterChipsReportWhichOneIsChosenAndHandBackTheRest() {
        var chosen: LibraryFilter? = null
        compose.setRemnaContent {
            LibraryScreen(
                uiState = LibraryUiState(groups = groups, savedCount = 2, loading = false),
                onFilterChange = { chosen = it },
            )
        }

        compose.onNodeWithText("All").assertIsSelected()
        compose.onNodeWithText("Words").assertIsNotSelected()

        compose.onNodeWithText("Words").performClick()

        assertEquals(LibraryFilter.Vocabulary, chosen)
    }

    /** Two different screens: nothing was ever saved, or this filter reaches none of it. */
    @Test
    fun anEmptyLibraryShowsTheIllustratedState() {
        setLibrary(LibraryUiState(savedCount = 0, loading = false))

        compose.onNodeWithText("Nothing saved yet").assertIsDisplayed()
        compose.onNodeWithText("Nothing here matches that search.").assertDoesNotExist()
    }

    @Test
    fun aFilterThatMatchesNothingShowsOneLineInstead() {
        setLibrary(LibraryUiState(filter = LibraryFilter.Vocabulary, savedCount = 2, loading = false))

        compose.onNodeWithText("No words saved yet.").assertIsDisplayed()
        compose.onNodeWithText("Nothing saved yet").assertDoesNotExist()
    }

    @Test
    fun aSearchThatMatchesNothingSaysSo() {
        setLibrary(LibraryUiState(query = "zzz", savedCount = 2, loading = false))

        compose.onNodeWithText("Nothing here matches that search.").assertIsDisplayed()
    }

    @Test
    fun aRowHandsBackTheItemItShows() {
        var clicked: SavedItem? = null
        compose.setRemnaContent {
            LibraryScreen(
                uiState = LibraryUiState(groups = groups, savedCount = 2, loading = false),
                onItemClick = { clicked = it },
            )
        }

        compose.onNode(hasContentDescription("Word: ubiquitous", substring = true)).performClick()

        assertEquals(SavedItemPreviews.word, clicked)
    }

    @Test
    fun theProfileTabCallsBack() {
        val tabs = mutableListOf<RemnaNavTab>()
        compose.setRemnaContent {
            LibraryScreen(
                uiState = LibraryUiState(groups = groups, savedCount = 2, loading = false),
                onTabClick = { tabs += it },
            )
        }

        compose.onNodeWithContentDescription("Profile").performClick()

        assertEquals(listOf(RemnaNavTab.Profile), tabs)
    }

    /** One chip per kind does not fit on a narrow phone. The row scrolls sideways. */
    @Test
    fun theFirstFiltersShowOnANarrowPhoneAndTheRowScrollsToTheLastOne() {
        setLibrary(LibraryUiState(groups = groups, savedCount = 2, loading = false), size = Screen.Compact)

        compose.onNodeWithText("All").assertIsDisplayed()
        compose.onNodeWithText("Events").assertIsDisplayed()
        compose.onNodeWithText("Words").assertIsDisplayed()
        compose.onNodeWithText("Places").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Contacts").performScrollTo().assertIsDisplayed()
        // The last chip of the row: the kind of step 5.
        compose.onNodeWithText("Notes").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun everyFilterCanBeReachedAtTheLargeFontSize() {
        setLibrary(
            LibraryUiState(groups = groups, savedCount = 2, loading = false),
            size = Screen.Compact,
            fontScale = LARGE_FONT_SCALE,
        )

        compose.onNodeWithText("All").assertIsDisplayed()
        compose.onNodeWithText("Events").assertIsDisplayed()
        compose.onNodeWithText("Places").performScrollTo().assertIsDisplayed()
        // The label of a chip is whole when the chip is on the screen.
        compose.onNodeWithText("Places", useUnmergedTree = true).assertTextNotCut()
        compose.onNodeWithText("Contacts").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Contacts", useUnmergedTree = true).assertTextNotCut()
        compose.onNodeWithText("Notes").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Notes", useUnmergedTree = true).assertTextNotCut()
    }

    @Test
    fun theNotesFilterHandsBackItsValueAndHasItsOwnEmptyLine() {
        val chosen = mutableListOf<LibraryFilter>()
        compose.setRemnaContent {
            LibraryScreen(
                uiState = LibraryUiState(filter = LibraryFilter.Note, savedCount = 2, loading = false),
                onFilterChange = { chosen += it },
            )
        }

        compose.onNodeWithText("No notes saved yet.").assertIsDisplayed()
        compose.onNodeWithText("Notes").performScrollTo().assertIsSelected()
        compose.onNodeWithText("Reminders").performScrollTo().performClick()

        assertEquals(listOf(LibraryFilter.Reminder), chosen)
    }

    @Test
    fun theContactsFilterHasItsOwnEmptyLine() {
        setLibrary(LibraryUiState(filter = LibraryFilter.Contact, savedCount = 2, loading = false))

        compose.onNodeWithText("No contacts saved yet.").assertIsDisplayed()
        compose.onNodeWithText("Contacts").performScrollTo().assertIsSelected()
    }

    @Test
    fun thePlacesFilterHandsBackItsValueAndHasItsOwnEmptyLine() {
        val chosen = mutableListOf<LibraryFilter>()
        compose.setRemnaContent {
            LibraryScreen(
                uiState = LibraryUiState(filter = LibraryFilter.Place, savedCount = 2, loading = false),
                onFilterChange = { chosen += it },
            )
        }

        compose.onNodeWithText("No places saved yet.").assertIsDisplayed()
        compose.onNodeWithText("Places").assertIsSelected()
        compose.onNodeWithText("Events").performClick()

        assertEquals(listOf(LibraryFilter.Calendar), chosen)
    }

    // Export (step 2)

    @Test
    fun exportShowsOnlyWhenAWordIsSaved() {
        setLibrary(LibraryUiState(groups = groups, savedCount = 2, wordCount = 0, loading = false))
        compose.onNodeWithText("Export").assertDoesNotExist()
    }

    @Test
    fun exportCallsBack() {
        var exports = 0
        compose.setRemnaContent {
            LibraryScreen(
                uiState = LibraryUiState(groups = groups, savedCount = 2, wordCount = 1, loading = false),
                onExportClick = { exports++ },
            )
        }

        compose.onNodeWithText("Export").assertIsDisplayed().performClick()

        assertEquals(1, exports)
    }

    /** The button shares the title row. Neither one may push the other off a narrow screen. */
    @Test
    fun theTitleAndExportFitAtTheLargeFontSize() {
        setLibrary(
            LibraryUiState(groups = groups, savedCount = 2, wordCount = 1, loading = false),
            size = Screen.Compact,
            fontScale = LARGE_FONT_SCALE,
        )

        // The first "Library" is the title. The nav bar below has a tab with the same word.
        compose.onAllNodesWithText("Library").onFirst().assertIsDisplayed()
        compose.onNodeWithText("Export").assertIsDisplayed()
    }

    private fun setLibrary(uiState: LibraryUiState, size: DpSize = Screen.Default, fontScale: Float = 1f) =
        compose.setRemnaContent(size = size, fontScale = fontScale) { LibraryScreen(uiState = uiState) }
}
