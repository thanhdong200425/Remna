package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
                onLibraryClick = {},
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
        var seeAll = 0
        compose.setRemnaContent {
            HomeScreen(
                uiState = HomeUiState(recent = SavedItemPreviews.items, loading = false),
                onSearchClick = { searches++ },
                onLibraryClick = { seeAll++ },
                onChooseScreenshotClick = {},
                onResumeClick = {},
                onItemClick = {},
                onRefresh = {},
            )
        }

        compose.onNodeWithContentDescription("Search saved items").performClick()
        compose.onNodeWithText("See all").performClick()

        assertEquals(1, searches)
        assertEquals(1, seeAll)
    }

    @Test
    fun aRowHandsBackTheItemItShows() {
        var clicked: SavedItem? = null
        compose.setRemnaContent {
            HomeScreen(
                uiState = HomeUiState(recent = SavedItemPreviews.items, loading = false),
                onSearchClick = {},
                onLibraryClick = {},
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

    @Test
    fun signInShowsWhileSignedOut() {
        var signs = 0
        compose.setRemnaContent(size = Screen.Compact, fontScale = LARGE_FONT_SCALE) {
            HomeScreen(
                uiState = HomeUiState(loading = false, authReady = true),
                onSearchClick = {},
                onLibraryClick = {},
                onChooseScreenshotClick = {},
                onResumeClick = {},
                onItemClick = {},
                onRefresh = {},
                onSignIn = { signs++ },
                onSignOut = {},
            )
        }

        compose.onNodeWithText("Sign in").performClick()
        compose.onNodeWithText("Sign out").assertDoesNotExist()
        assertEquals(1, signs)
    }

    @Test
    fun aSignedInEmailOffersSignOut() {
        var outs = 0
        compose.setRemnaContent {
            HomeScreen(
                uiState = HomeUiState(loading = false, authReady = true, signedInEmail = "an@example.com"),
                onSearchClick = {},
                onLibraryClick = {},
                onChooseScreenshotClick = {},
                onResumeClick = {},
                onItemClick = {},
                onRefresh = {},
                onSignIn = {},
                onSignOut = { outs++ },
            )
        }

        compose.onNodeWithText("an@example.com").assertIsDisplayed()
        compose.onNodeWithText("Sign out").performClick()
        compose.onNodeWithText("Sign in").assertDoesNotExist()
        assertEquals(1, outs)
    }

    private fun setHome(
        uiState: HomeUiState,
        size: androidx.compose.ui.unit.DpSize = Screen.Default,
        fontScale: Float = 1f,
    ) = compose.setRemnaContent(size = size, fontScale = fontScale) {
        HomeScreen(
            uiState = uiState,
            onSearchClick = {},
            onLibraryClick = {},
            onChooseScreenshotClick = {},
            onResumeClick = {},
            onItemClick = {},
            onRefresh = {},
        )
    }
}
