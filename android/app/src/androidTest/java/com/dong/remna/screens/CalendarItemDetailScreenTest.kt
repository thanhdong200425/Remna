@file:OptIn(ExperimentalTime::class)

package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import com.dong.remna.core.common.DomainError
import com.dong.remna.feature.library.ui.SavedItemPreviews
import com.dong.remna.feature.library.ui.detail.CalendarItemDetailScreen
import com.dong.remna.feature.library.ui.detail.SavedItemDetailUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import kotlin.time.ExperimentalTime

class CalendarItemDetailScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val loaded = SavedItemDetailUiState(item = SavedItemPreviews.event, loading = false)

    @Test
    fun everyFieldOfTheSavedEventIsOnScreen() {
        setDetail(loaded)

        compose.onNodeWithText("Saved event").assertIsDisplayed()
        compose.onNodeWithText("Team planning").assertIsDisplayed()
        compose.onNodeWithText("Meeting room 2").assertIsDisplayed()
        compose.onNodeWithText("Bring the roadmap deck.").assertIsDisplayed()
        compose.onNodeWithText("Open in Android Calendar").assertIsDisplayed()
    }

    /** `RemnaIconRow` draws nothing for a null value, which is how these rows disappear. */
    @Test
    fun anEventWithNoLocationAndNoNotesShowsNeitherRow() {
        setDetail(
            SavedItemDetailUiState(
                item = SavedItemPreviews.event.copy(location = null, notes = null),
                loading = false,
            ),
        )

        compose.onNodeWithText("Meeting room 2").assertDoesNotExist()
        compose.onNodeWithText("Bring the roadmap deck.").assertDoesNotExist()
        compose.onNodeWithText("Team planning").assertIsDisplayed()
    }

    @Test
    fun theLoadingShellSaysWhatItIsWaitingFor() {
        setDetail(SavedItemDetailUiState())

        compose.onNodeWithText("Loading event…").assertIsDisplayed()
        compose.onNodeWithText("Retry").assertDoesNotExist()
    }

    @Test
    fun aFailedLoadShowsTheReasonAndARetry() {
        var retries = 0
        compose.setRemnaContent {
            CalendarItemDetailScreen(
                uiState = SavedItemDetailUiState(loading = false, error = DomainError.Unreachable),
                onRetry = { retries++ },
            )
        }

        compose.onNodeWithText("Retry").performClick()

        assertEquals(1, retries)
    }

    /** Delete is not reversible, so the dialog is the only way to reach the callback. */
    @Test
    fun deleteAsksBeforeItDeletes() {
        var deletes = 0
        compose.setRemnaContent {
            CalendarItemDetailScreen(uiState = loaded, onDelete = { deletes++ })
        }

        compose.onNodeWithText("Delete event and screenshot").performClick()
        assertEquals(0, deletes)

        compose.onNodeWithText("Delete calendar event?").assertIsDisplayed()
        compose.onNodeWithText("Delete").performClick()

        assertEquals(1, deletes)
    }

    @Test
    fun theDeleteDialogCanBeBackedOutOf() {
        var deletes = 0
        compose.setRemnaContent {
            CalendarItemDetailScreen(uiState = loaded, onDelete = { deletes++ })
        }

        compose.onNodeWithText("Delete event and screenshot").performClick()
        compose.onNodeWithText("Cancel").performClick()

        compose.onNodeWithText("Delete calendar event?").assertDoesNotExist()
        assertEquals(0, deletes)
    }

    @Test
    fun bothActionsStayOnScreenOnANarrowPhone() {
        setDetail(loaded, size = Screen.Compact)

        compose.onNodeWithText("Open in Android Calendar").assertIsDisplayed()
        compose.onNodeWithText("Delete event and screenshot").assertIsDisplayed()
    }

    @Test
    fun bothActionsStayOnScreenAtTheLargeFontSize() {
        setDetail(loaded, size = Screen.Compact, fontScale = LARGE_FONT_SCALE)

        compose.onNodeWithText("Open in Android Calendar").assertIsDisplayed()
        compose.onNodeWithText("Delete event and screenshot").assertIsDisplayed()
    }

    private fun setDetail(uiState: SavedItemDetailUiState, size: DpSize = Screen.Default, fontScale: Float = 1f) =
        compose.setRemnaContent(size = size, fontScale = fontScale) {
            CalendarItemDetailScreen(uiState = uiState)
        }
}
