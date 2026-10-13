package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.dong.remna.core.designsystem.components.RemnaNavTab
import com.dong.remna.core.domain.analysis.ResumePoint
import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.domain.onboarding.ChecklistStep
import com.dong.remna.feature.library.ui.SavedItemPreviews
import com.dong.remna.feature.library.ui.home.HomeScreen
import com.dong.remna.feature.library.ui.home.HomeUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class HomeScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theRecentRowsShowWithTheirKindAndTitle() {
        setHome(HomeUiState(recent = SavedItemPreviews.items, loading = false))

        compose.onNode(hasContentDescription("Event: Team planning", substring = true)).assertIsDisplayed()
        compose.onNode(hasContentDescription("Word: ubiquitous", substring = true)).assertIsDisplayed()
    }

    /** The first frame must not flash "nothing saved yet" at someone who has saved plenty. */
    @Test
    fun aLoadStillRunningSaysNothingAboutAnEmptyLibrary() {
        setHome(HomeUiState(loading = true))

        compose.onNodeWithText("Your saved items will appear here.").assertDoesNotExist()
    }

    @Test
    fun anEmptyLibrarySaysSoOnceTheLoadHasFinished() {
        setHome(HomeUiState(loading = false))

        compose.onNodeWithText("Your saved items will appear here.").assertIsDisplayed()
    }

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

    @Test
    fun theSearchButtonAndSeeAllBothOpenTheLibrary() {
        var searches = 0
        val tabs = mutableListOf<RemnaNavTab>()
        compose.setRemnaContent {
            HomeScreen(
                uiState = HomeUiState(recent = SavedItemPreviews.items, loading = false),
                onSearchClick = { searches++ },
                onTabClick = { tabs += it },
                onChooseScreenshotClick = {},
                onResumeClick = {},
                onItemClick = {},
                onRefresh = {},
            )
        }

        compose.onNodeWithContentDescription("Search saved items").performClick()
        compose.onNodeWithText("See all").performClick()

        assertEquals(1, searches)
        assertEquals(listOf(RemnaNavTab.Library), tabs)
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
        compose.onNodeWithText(
            "Turn a screenshot into an event, a word, a place, a contact, a task, a reminder or a note.",
        ).assertIsDisplayed()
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

    private fun setHome(
        uiState: HomeUiState,
        size: androidx.compose.ui.unit.DpSize = Screen.Default,
        fontScale: Float = 1f,
    ) = compose.setRemnaContent(size = size, fontScale = fontScale) {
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
