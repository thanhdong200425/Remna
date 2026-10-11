package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.DpSize
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.analysis.SampleKind
import com.dong.remna.feature.onboarding.ui.samples.SamplePickerScreen
import com.dong.remna.feature.onboarding.ui.samples.SamplePickerUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SamplePickerScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theFirstRunShowsTheSamplesAndSkip() {
        setScreen(fromChecklist = false)

        compose.onNodeWithText("Try it with a sample").assertIsDisplayed()
        compose.onNodeWithText("An event poster").assertIsDisplayed()
        compose.onNodeWithText("A sentence with a new word").assertIsDisplayed()
        compose.onNodeWithText("Skip").assertIsDisplayed()
        compose.onNodeWithContentDescription("Go back").assertDoesNotExist()
    }

    /** Opened again from Home: Back is the way out, and there is nothing to skip. */
    @Test
    fun fromTheChecklistThereIsBackAndNoSkip() {
        setScreen(fromChecklist = true)

        compose.onNodeWithText("Try it with a sample").assertIsDisplayed()
        compose.onNodeWithContentDescription("Go back").assertIsDisplayed()
        compose.onNodeWithText("Skip").assertDoesNotExist()
    }

    /** The picker lists only the kinds that work in this build. The intro shows all six. */
    @Test
    fun aKindWithNoSampleHasNoTile() {
        setScreen(fromChecklist = false)

        compose.onNodeWithText("Place").assertDoesNotExist()
        compose.onNodeWithText("Becomes a place on your map").assertDoesNotExist()
    }

    @Test
    fun eachSampleHandsBackItsKind() {
        val chosen = mutableListOf<SampleKind>()
        setScreen(fromChecklist = true, onSampleChosen = { chosen += it })

        compose.onNodeWithText("An event poster").performClick()
        compose.onNodeWithText("A sentence with a new word").performClick()

        assertEquals(listOf(SampleKind.Event, SampleKind.Word), chosen)
    }

    /** One sample is being drawn. A tap on the other tile must not start a second one. */
    @Test
    fun noTileCanBeTappedWhileASampleIsPrepared() {
        val chosen = mutableListOf<SampleKind>()
        setScreen(
            fromChecklist = true,
            uiState = SamplePickerUiState(preparing = SampleKind.Event),
            onSampleChosen = { chosen += it },
        )

        compose.onNodeWithText("A sentence with a new word").performClick()

        assertEquals(emptyList<SampleKind>(), chosen)
    }

    @Test
    fun skipCallsBack() {
        var skipped = 0
        setScreen(fromChecklist = false, onSkip = { skipped++ })

        compose.onNodeWithText("Skip").performClick()

        assertEquals(1, skipped)
    }

    @Test
    fun aSampleThatFailedSaysSo() {
        setScreen(
            fromChecklist = true,
            uiState = SamplePickerUiState(error = DomainError.Unknown(IllegalStateException())),
        )

        compose.onNodeWithText("Remnas could not prepare the sample. Tap it again.").assertIsDisplayed()
    }

    @Test
    fun bothSamplesCanBeReachedOnANarrowPhoneAtTheLargeFontSize() {
        setScreen(fromChecklist = false, size = Screen.Compact, fontScale = LARGE_FONT_SCALE)

        compose.onNodeWithText("Skip").assertIsDisplayed()
        compose.onNodeWithText("An event poster").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("A sentence with a new word").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Becomes a vocabulary card").performScrollTo().assertIsDisplayed()
    }

    private fun setScreen(
        fromChecklist: Boolean,
        uiState: SamplePickerUiState = SamplePickerUiState(),
        onSampleChosen: (SampleKind) -> Unit = {},
        onSkip: () -> Unit = {},
        size: DpSize = Screen.Default,
        fontScale: Float = 1f,
    ) = compose.setRemnaContent(size = size, fontScale = fontScale) {
        SamplePickerScreen(
            uiState = uiState,
            fromChecklist = fromChecklist,
            onSampleChosen = onSampleChosen,
            onSkip = onSkip,
            onBack = {},
        )
    }
}
