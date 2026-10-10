package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.dong.remna.core.designsystem.components.RemnaNavTab
import com.dong.remna.core.domain.analysis.ResumePoint
import com.dong.remna.core.domain.library.SavedItem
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

        compose.onNodeWithText("Your confirmed events and words will appear here.").assertDoesNotExist()
    }

    @Test
    fun anEmptyLibrarySaysSoOnceTheLoadHasFinished() {
        setHome(HomeUiState(loading = false))

        compose.onNodeWithText("Your confirmed events and words will appear here.").assertIsDisplayed()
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
        compose.onNodeWithText("Turn a screenshot into an event or a word.").assertIsDisplayed()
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
