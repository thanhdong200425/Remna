package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.dong.remna.core.common.CalendarLabels
import com.dong.remna.core.common.LibraryFilter
import com.dong.remna.core.common.UpcomingDay
import com.dong.remna.core.common.UpcomingItem
import com.dong.remna.core.designsystem.components.RemnaNavTab
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.analysis.ResumePoint
import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.domain.onboarding.ChecklistStep
import com.dong.remna.feature.library.ui.SavedItemPreviews
import com.dong.remna.feature.library.ui.home.HomeScreen
import com.dong.remna.feature.library.ui.home.HomeUiState
import com.dong.remna.feature.library.ui.savedItemSubtitle
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class HomeScreenTest {

    @get:Rule
    val compose = createComposeRule()

    // --- "Up next" and "Recently saved" -----------------------------------------------------------

    private val tonight =
        UpcomingItem(SavedItemPreviews.event, LocalDate(2026, 9, 8), LocalTime(19, 0), UpcomingDay.Today)
    private val dueTomorrow = UpcomingItem(SavedItemPreviews.task, LocalDate(2026, 9, 9), null, UpcomingDay.Tomorrow)
    private val nextWeek =
        UpcomingItem(SavedItemPreviews.reminder, LocalDate(2026, 9, 15), LocalTime(18, 0), UpcomingDay.Later)

    /** The time is written by the platform formatter, so the test asks it for the same label. */
    @Test
    fun anUpNextRowSaysTodayOrTomorrowAndTheDateOfALaterDay() {
        setHome(HomeUiState(upNext = listOf(tonight, dueTomorrow, nextWeek), loading = false))

        compose.onNodeWithText("Up next").assertIsDisplayed()
        compose.onNodeWithContentDescription(
            "Event: Team planning. Today · ${CalendarLabels.localTime(LocalTime(19, 0))}",
        ).assertIsDisplayed()
        // A task with only a due date has no time to show.
        compose.onNodeWithContentDescription("Task: Send the sales report. Tomorrow").assertIsDisplayed()
        compose.onNodeWithContentDescription(
            "Reminder: Call mom. ${savedItemSubtitle(SavedItemPreviews.reminder)}",
        ).performScrollTo().assertIsDisplayed()
    }

    /** One of the two sections, never both: the newest items would be on Home twice. */
    @Test
    fun upNextTakesThePlaceOfRecentlySaved() {
        setHome(HomeUiState(upNext = listOf(tonight), recent = SavedItemPreviews.items, loading = false))

        compose.onNodeWithText("Up next").assertIsDisplayed()
        compose.onNodeWithText("Recently saved").assertDoesNotExist()
        compose.onNode(hasContentDescription("Word: ubiquitous", substring = true)).assertDoesNotExist()
    }

    @Test
    fun theNewestItemsShowWhenNothingIsUpNext() {
        setHome(HomeUiState(recent = SavedItemPreviews.items, loading = false))

        compose.onNodeWithText("Recently saved").assertIsDisplayed()
        compose.onNodeWithText("Up next").assertDoesNotExist()
        compose.onNode(hasContentDescription("Event: Team planning", substring = true)).assertIsDisplayed()
        compose.onNode(hasContentDescription("Word: ubiquitous", substring = true)).assertIsDisplayed()
    }

    /** No section with nothing in it, and no line that says items "will appear here". */
    @Test
    fun anEmptyLibraryShowsNeitherSectionAndNoPlaceholder() {
        setHome(HomeUiState(loading = false))

        compose.onNodeWithText("Up next").assertDoesNotExist()
        compose.onNodeWithText("Recently saved").assertDoesNotExist()
        compose.onNodeWithText("Your saved items will appear here.").assertDoesNotExist()
        compose.onNodeWithText("Library").assertIsDisplayed()
    }

    // --- the Library tiles ------------------------------------------------------------------------

    /** A tile reads as one node: its word, and its number when it has saved items. */
    @Test
    fun aTileShowsItsNumberOnlyWhenItHasSavedItems() {
        setHome(
            HomeUiState(
                savedCount = 3,
                countByKind = mapOf(AnalysisKind.Vocabulary to 2, AnalysisKind.Calendar to 1),
                loading = false,
            ),
        )

        compose.onNodeWithContentDescription("All, 3").assertIsDisplayed()
        compose.onNodeWithContentDescription("Events, 1").assertIsDisplayed()
        compose.onNodeWithContentDescription("Words, 2").assertIsDisplayed()
        compose.onNodeWithContentDescription("Places").assertIsDisplayed()
    }

    /** The tiles are also the list of what Remnas reads, so a new user sees all eight. */
    @Test
    fun everyKindHasATileBeforeAnythingIsSaved() {
        setHome(HomeUiState(loading = false))

        listOf("All", "Events", "Words", "Places", "Contacts", "Tasks", "Reminders", "Notes").forEach { word ->
            compose.onNodeWithContentDescription(word).performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun aTileHandsBackItsFilter() {
        val chosen = mutableListOf<LibraryFilter>()
        compose.setRemnaContent {
            HomeScreen(
                uiState = HomeUiState(
                    savedCount = 2,
                    countByKind = mapOf(AnalysisKind.Vocabulary to 2),
                    loading = false,
                ),
                onSearchClick = {},
                onTabClick = {},
                onChooseScreenshotClick = {},
                onResumeClick = {},
                onItemClick = {},
                onRefresh = {},
                onFilterClick = { chosen += it },
            )
        }

        compose.onNodeWithContentDescription("Words, 2").performClick()
        compose.onNodeWithContentDescription("All, 2").performClick()
        compose.onNodeWithContentDescription("Notes").performClick()

        assertEquals(listOf(LibraryFilter.Vocabulary, LibraryFilter.All, LibraryFilter.Note), chosen)
    }

    /** 360dp is the width of many phones. Four tiles in a row there is the drawing the user chose. */
    @Test
    fun theTilesAreFourInARowOnACommonPhone() {
        setHome(HomeUiState(loading = false), size = DpSize(360.dp, 760.dp))

        assertEquals(tileTop("All"), tileTop("Places"))
        assertEquals(tileTop("Contacts"), tileTop("Notes"))
        assertTrue(tileTop("Contacts") > tileTop("All"))
    }

    /** The longest word does not fit a quarter of a narrow phone at the large font size. */
    @Test
    fun theTilesAreTwoInARowWhenAWordDoesNotFitFour() {
        setHome(HomeUiState(loading = false), size = Screen.Compact, fontScale = LARGE_FONT_SCALE)

        assertEquals(tileTop("All"), tileTop("Events"))
        assertTrue(tileTop("Words") > tileTop("All"))
        compose.onNodeWithContentDescription("Notes").performScrollTo().assertIsDisplayed()
    }

    private fun tileTop(word: String) = compose.onNodeWithContentDescription(word).getUnclippedBoundsInRoot().top

    // --- the screenshot card ----------------------------------------------------------------------

    @Test
    fun resumeDraftAppearsOnlyWhenThereIsAFlowToResume() {
        setHome(HomeUiState(loading = false))
        compose.onNodeWithText("Resume draft").assertDoesNotExist()
    }

    @Test
    fun resumeDraftShowsAndCallsBackWhenAFlowIsWaiting() {
        var resumed = 0
        compose.setRemnaContent {
            HomeScreen(
                uiState = HomeUiState(resumePoint = ResumePoint.ReviewWord, loading = false),
                onSearchClick = {},
                onTabClick = {},
                onChooseScreenshotClick = {},
                onResumeClick = { resumed++ },
                onItemClick = {},
                onRefresh = {},
            )
        }

        compose.onNodeWithText("Resume draft").performClick()

        assertEquals(1, resumed)
    }

    /** "See all" is gone: the "All" tile and the Library tab open the list. */
    @Test
    fun theSearchButtonCallsBackAndThereIsNoSeeAll() {
        var searches = 0
        compose.setRemnaContent {
            HomeScreen(
                uiState = HomeUiState(recent = SavedItemPreviews.items, loading = false),
                onSearchClick = { searches++ },
                onTabClick = {},
                onChooseScreenshotClick = {},
                onResumeClick = {},
                onItemClick = {},
                onRefresh = {},
            )
        }

        compose.onNodeWithContentDescription("Search saved items").performClick()

        assertEquals(1, searches)
        compose.onNodeWithText("See all").assertDoesNotExist()
    }

    @Test
    fun aRowHandsBackTheItemItShows() {
        var clicked: SavedItem? = null
        compose.setRemnaContent {
            HomeScreen(
                uiState = HomeUiState(recent = SavedItemPreviews.items, loading = false),
                onSearchClick = {},
                onTabClick = {},
                onChooseScreenshotClick = {},
                onResumeClick = {},
                onItemClick = { clicked = it },
                onRefresh = {},
            )
        }

        compose.onNode(hasContentDescription("Word: ubiquitous", substring = true)).performClick()

        assertEquals(SavedItemPreviews.word, clicked)
    }

    @Test
    fun anUpNextRowHandsBackItsItem() {
        var clicked: SavedItem? = null
        compose.setRemnaContent {
            HomeScreen(
                uiState = HomeUiState(upNext = listOf(dueTomorrow), loading = false),
                onSearchClick = {},
                onTabClick = {},
                onChooseScreenshotClick = {},
                onResumeClick = {},
                onItemClick = { clicked = it },
                onRefresh = {},
            )
        }

        compose.onNode(hasContentDescription("Task: Send the sales report", substring = true)).performClick()

        assertEquals(SavedItemPreviews.task, clicked)
    }

    @Test
    fun theHeroActionStaysOnScreenOnANarrowPhone() {
        setHome(HomeUiState(recent = SavedItemPreviews.items, loading = false), size = Screen.Compact)

        compose.onNodeWithText("Choose screenshot").assertIsDisplayed()
        compose.onNodeWithContentDescription("Choose a screenshot").assertIsDisplayed()
    }

    @Test
    fun theHeroActionStaysOnScreenAtTheLargeFontSize() {
        setHome(
            HomeUiState(recent = SavedItemPreviews.items, loading = false),
            size = Screen.Compact,
            fontScale = LARGE_FONT_SCALE,
        )

        compose.onNodeWithText("Choose screenshot").assertIsDisplayed()
        compose.onNodeWithText("Turn a screenshot into an action.").assertIsDisplayed()
    }

    /** The card has one sentence. The intro says the rest, and the kinds are the tiles. */
    @Test
    fun theCardHasNoEyebrowAndNoSecondLine() {
        setHome(HomeUiState(loading = false))

        compose.onNodeWithText("Turn a screenshot into an action.").assertIsDisplayed()
        compose.onNodeWithText("SCREENSHOTS").assertDoesNotExist()
        compose.onNodeWithText("You review every field before anything is saved.").assertDoesNotExist()
    }

    /** The account actions are on the Profile tab. Home only opens it, from the nav bar. */
    @Test
    fun theProfileTabCallsBackAndHomeHasNoAccountActions() {
        val tabs = mutableListOf<RemnaNavTab>()
        compose.setRemnaContent {
            HomeScreen(
                uiState = HomeUiState(loading = false),
                onSearchClick = {},
                onTabClick = { tabs += it },
                onChooseScreenshotClick = {},
                onResumeClick = {},
                onItemClick = {},
                onRefresh = {},
            )
        }

        compose.onNodeWithText("Sign out").assertDoesNotExist()
        compose.onNodeWithText("Delete account").assertDoesNotExist()
        compose.onNodeWithContentDescription("Profile").performClick()

        assertEquals(listOf(RemnaNavTab.Profile), tabs)
    }

    // --- onboarding checklist ---------------------------------------------------------------------

    @Test
    fun theChecklistShowsItsThreeStepsAndHowFarTheUserIs() {
        setHome(HomeUiState(loading = false, checklist = setOf(ChecklistStep.TrySample)))

        compose.onNodeWithText("Get started").assertIsDisplayed()
        compose.onNodeWithText("1 of 3").assertIsDisplayed()
        compose.onNodeWithText("Share a screenshot to Remnas").assertIsDisplayed()
        compose.onNodeWithText("Save your first item").assertIsDisplayed()
    }

    @Test
    fun aHiddenOrFinishedChecklistIsNotThere() {
        setHome(HomeUiState(loading = false, checklist = null))

        compose.onNodeWithText("Get started").assertDoesNotExist()
    }

    /** A done step has nothing left to do: it says Done and is not a button. */
    @Test
    fun aDoneStepSaysDoneAndCannotBeTapped() {
        setHome(HomeUiState(loading = false, checklist = setOf(ChecklistStep.TrySample)))

        compose.onNode(hasText("Try a sample") and hasText("Done")).assertIsDisplayed()
        compose.onNode(hasText("Try a sample") and hasClickAction()).assertDoesNotExist()
        compose.onNode(hasText("Share a screenshot to Remnas") and hasClickAction()).assertIsDisplayed()
    }

    @Test
    fun anOpenStepAndHideCallBack() {
        val clicked = mutableListOf<ChecklistStep>()
        var hidden = 0
        compose.setRemnaContent {
            HomeScreen(
                uiState = HomeUiState(loading = false, checklist = emptySet()),
                onSearchClick = {},
                onTabClick = {},
                onChooseScreenshotClick = {},
                onResumeClick = {},
                onItemClick = {},
                onRefresh = {},
                onChecklistStepClick = { clicked += it },
                onHideChecklist = { hidden++ },
            )
        }

        compose.onNodeWithText("Share a screenshot to Remnas").performClick()
        compose.onNodeWithText("Save your first item").performScrollTo().performClick()
        compose.onNodeWithText("Hide").performClick()

        assertEquals(listOf(ChecklistStep.ShareScreenshot, ChecklistStep.SaveOwnItem), clicked)
        assertEquals(1, hidden)
    }

    @Test
    fun theChecklistCanBeReachedOnANarrowPhoneAtTheLargeFontSize() {
        setHome(
            HomeUiState(loading = false, checklist = emptySet()),
            size = Screen.Compact,
            fontScale = LARGE_FONT_SCALE,
        )

        compose.onNodeWithText("Hide").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Save your first item").performScrollTo().assertIsDisplayed()
    }

    private fun setHome(uiState: HomeUiState, size: DpSize = Screen.Default, fontScale: Float = 1f) =
        compose.setRemnaContent(size = size, fontScale = fontScale) {
            HomeScreen(
                uiState = uiState,
                onSearchClick = {},
                onTabClick = {},
                onChooseScreenshotClick = {},
                onResumeClick = {},
                onItemClick = {},
                onRefresh = {},
            )
        }
}
