package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.dong.remna.core.common.DomainError
import com.dong.remna.feature.intake.ui.preview.PreviewScreen
import com.dong.remna.feature.intake.ui.preview.PreviewUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The last screen before anything is uploaded, so its copy is the promise Remna makes. */
class PreviewScreenTest {

    @get:Rule
    val compose = createComposeRule()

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
        compose.onNodeWithText("Remnas is asking Gemini to find one action in this screenshot.").assertIsDisplayed()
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

        compose.onNodeWithText("No event or word in this one").assertIsDisplayed()
        compose.onNodeWithText("Nothing to extract.").assertIsDisplayed()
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
