@file:OptIn(ExperimentalTime::class)

package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.analysis.SampleKind
import com.dong.remna.core.domain.usage.Plan
import com.dong.remna.core.domain.usage.ScanUsage
import com.dong.remna.feature.intake.ui.preview.PreviewScreen
import com.dong.remna.feature.intake.ui.preview.PreviewUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** The last screen before anything is uploaded, so its copy is the promise Remna makes. */
class PreviewScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val nothingFound = PreviewUiState(
        nothingFound = DomainError.Api(
            422,
            "UNSUPPORTED_SCREENSHOT",
            "Remnas found nothing to save in this screenshot.",
        ),
    )
    private val freeUsage = ScanUsage(
        plan = Plan.Free,
        used = 1,
        limit = 3,
        resetsAt = Instant.parse("2026-11-16T00:00:00Z"),
    )

    @Test
    fun theIdleScreenPromisesNothingHasBeenUploadedYet() {
        compose.setRemnaContent { PreviewScreen(PreviewUiState(), {}, {}, {}) }

        compose.onNodeWithText("Review before upload").assertIsDisplayed()
        compose.onNodeWithText("Nothing leaves your phone until you tap analyze.").assertIsDisplayed()
        compose.onNodeWithText("Analyze").assertIsDisplayed()
    }

    @Test
    fun analyzingRenamesTheScreenAndStopsTheUserCancellingHalfway() {
        compose.setRemnaContent { PreviewScreen(PreviewUiState(analyzing = true), {}, {}, {}) }

        compose.onNodeWithText("Analyzing").assertIsDisplayed()
        compose.onNodeWithText(
            "Remnas is reading this screenshot. You review everything before it is saved.",
        ).assertIsDisplayed()
        compose.onNodeWithText("Cancel").assertIsNotEnabled()
    }

    /** The label has to say whether the last attempt counted. */
    @Test
    fun aFailureTurnsAnalyzeIntoRetry() {
        compose.setRemnaContent {
            PreviewScreen(PreviewUiState(error = DomainError.Network), {}, {}, {})
        }

        compose.onNodeWithText("Retry").assertIsDisplayed()
    }

    /** No Retry here: the backend deletes the upload before answering this way. */
    @Test
    fun anUnsupportedScreenshotOffersOnlyADifferentScreenshot() {
        compose.setRemnaContent {
            PreviewScreen(
                PreviewUiState(nothingFound = DomainError.Api(422, "UNSUPPORTED_SCREENSHOT", "Nothing to extract.")),
                {},
                {},
                {},
            )
        }

        compose.onNodeWithText("Nothing to save in this one").assertIsDisplayed()
        compose.onNodeWithText("Nothing to extract.").assertIsDisplayed()
        compose.onNodeWithText("Try another").assertIsDisplayed()
        compose.onNodeWithText("Back home").assertIsDisplayed()
    }

    /** The server gives the scan back for this answer. Testers thought it was lost. */
    @Test
    fun anUnsupportedScreenshotSaysNoScanWasUsedAndHowManyAreLeft() {
        compose.setRemnaContent { PreviewScreen(nothingFound.copy(scanUsage = freeUsage), {}, {}, {}) }

        compose.onNodeWithText("No scan used. 2 of 3 scans left this week.").assertIsDisplayed()
    }

    @Test
    fun withNoUsageLoadedItSaysOnlyThatNoScanWasUsed() {
        compose.setRemnaContent { PreviewScreen(nothingFound, {}, {}, {}) }

        compose.onNodeWithText("No scan used.").assertIsDisplayed()
    }

    @Test
    fun theNoScanRowAndBothActionsStayOnScreenAtTheLargeFontSize() {
        compose.setRemnaContent(size = Screen.Compact, fontScale = LARGE_FONT_SCALE) {
            PreviewScreen(nothingFound.copy(scanUsage = freeUsage), {}, {}, {})
        }

        compose.onNodeWithText("No scan used. 2 of 3 scans left this week.").assertIsDisplayed()
        compose.onNodeWithText("Try another").assertIsDisplayed()
        compose.onNodeWithText("Back home").assertIsDisplayed()
    }

    @Test
    fun analyzeCallsBack() {
        var analyzed = 0
        compose.setRemnaContent { PreviewScreen(PreviewUiState(), { analyzed++ }, {}, {}) }

        compose.onNodeWithText("Analyze").performClick()

        assertEquals(1, analyzed)
    }

    @Test
    fun aSampleSaysItIsMadeUpBeforeAnythingIsUploaded() {
        compose.setRemnaContent { PreviewScreen(PreviewUiState(sample = SampleKind.Event), {}, {}, {}) }

        compose.onNodeWithText("Demo · step 1 of 3").assertIsDisplayed()
        compose.onNodeWithText("This sample screenshot is made up. Tap Analyze to see what Remnas finds.")
            .assertIsDisplayed()
        compose.onNodeWithText("Analyze").assertIsDisplayed()
    }

    /** The word demo has one more screen, and Preview already knows it. */
    @Test
    fun theWordSampleCountsFourSteps() {
        compose.setRemnaContent { PreviewScreen(PreviewUiState(sample = SampleKind.Word), {}, {}, {}) }

        compose.onNodeWithText("Demo · step 1 of 4").assertIsDisplayed()
    }

    /** Skip discards the sample and opens Home, which is what Cancel does on this screen. */
    @Test
    fun skipInTheDemoHeaderCancels() {
        var cancelled = 0
        compose.setRemnaContent {
            PreviewScreen(PreviewUiState(sample = SampleKind.Event), onAnalyze = {}, onCancel = { cancelled++ }, {})
        }

        compose.onNodeWithText("Skip").performClick()

        assertEquals(1, cancelled)
    }

    @Test
    fun aScreenshotOfTheUserShowsNoDemoHeader() {
        compose.setRemnaContent { PreviewScreen(PreviewUiState(), {}, {}, {}) }

        compose.onNodeWithText("Skip").assertDoesNotExist()
        compose.onNodeWithText("Demo · step 1 of 3").assertDoesNotExist()
    }

    @Test
    fun bothActionsStayOnScreenOnANarrowPhone() {
        compose.setRemnaContent(size = Screen.Compact) { PreviewScreen(PreviewUiState(), {}, {}, {}) }

        compose.onNodeWithText("Cancel").assertIsDisplayed()
        compose.onNodeWithText("Analyze").assertIsDisplayed()
    }

    @Test
    fun bothActionsStayOnScreenAtTheLargeFontSize() {
        compose.setRemnaContent(size = Screen.Compact, fontScale = LARGE_FONT_SCALE) {
            PreviewScreen(PreviewUiState(), {}, {}, {})
        }

        compose.onNodeWithText("Cancel").assertIsDisplayed()
        compose.onNodeWithText("Analyze").assertIsDisplayed()
    }
}
