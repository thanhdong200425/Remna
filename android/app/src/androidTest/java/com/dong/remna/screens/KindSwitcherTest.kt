package com.dong.remna.screens

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.analysis.KindChoices
import com.dong.remna.feature.draft.ui.switchkind.KindSwitcherContent
import com.dong.remna.feature.draft.ui.switchkind.KindSwitcherUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class KindSwitcherTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theKindTheModelSawIsAChipAndMoreIsLeftOut() {
        setContent(state(chips = listOf(AnalysisKind.Vocabulary)))

        compose.onNodeWithText("Event").assertIsDisplayed().assertIsSelected()
        compose.onNodeWithText("Word").assertIsDisplayed()
        // Every kind is a chip already, so More would open an empty list.
        compose.onAllNodesWithText("More").assertCountEquals(0)
    }

    /** An invitation with a street address: the event draft offers "Place". */
    @Test
    fun aPlaceTheModelSawIsAChipWithItsOwnName() {
        var chosen: AnalysisKind? = null
        setContent(
            state(chips = listOf(AnalysisKind.Place), more = listOf(AnalysisKind.Vocabulary)),
            onKindClick = { chosen = it },
        )

        compose.onNodeWithText("Place").assertIsDisplayed().performClick()

        assertEquals(AnalysisKind.Place, chosen)
        compose.onNodeWithText("More").assertIsDisplayed()
    }

    /** A business card with an office address: the contact draft offers "Place", and the reverse. */
    @Test
    fun aContactChipHasItsOwnName() {
        setContent(state(chips = listOf(AnalysisKind.Contact, AnalysisKind.Place)))

        compose.onNodeWithText("Contact").assertIsDisplayed()
        compose.onNodeWithText("Place").assertIsDisplayed()
    }

    /**
     * The AI never lists a note next to another kind, because almost every screenshot has text.
     * So "Note" is not a chip of another draft. It is always behind More.
     */
    @Test
    fun aNoteIsBehindMore() {
        setContent(state(more = listOf(AnalysisKind.Note)))

        compose.onNodeWithText("Event").assertIsDisplayed()
        compose.onNodeWithText("More").assertIsDisplayed()
        compose.onAllNodesWithText("Note").assertCountEquals(0)
    }

    @Test
    fun theMoreSheetNamesANoteAndHandsItBack() {
        var chosen: AnalysisKind? = null
        setContent(state(more = listOf(AnalysisKind.Note), showMore = true), onKindClick = { chosen = it })

        compose.onNodeWithText("Note").performClick()

        assertEquals(AnalysisKind.Note, chosen)
    }

    @Test
    fun aKindTheModelDidNotSeeIsBehindMore() {
        setContent(state(more = listOf(AnalysisKind.Vocabulary)))

        compose.onNodeWithText("Event").assertIsDisplayed()
        compose.onNodeWithText("More").assertIsDisplayed()
        compose.onAllNodesWithText("Word").assertCountEquals(0)
    }

    @Test
    fun tappingAChipHandsBackThatKind() {
        var chosen: AnalysisKind? = null
        setContent(state(chips = listOf(AnalysisKind.Vocabulary)), onKindClick = { chosen = it })

        compose.onNodeWithText("Word").performClick()

        assertEquals(AnalysisKind.Vocabulary, chosen)
    }

    /** There is nothing to switch to, so the chip the draft is on must not start anything. */
    @Test
    fun tappingTheCurrentKindDoesNothing() {
        var chosen: AnalysisKind? = null
        setContent(state(chips = listOf(AnalysisKind.Vocabulary)), onKindClick = { chosen = it })

        compose.onNodeWithText("Event").performClick()

        assertEquals(null, chosen)
    }

    @Test
    fun theMoreSheetListsTheOtherKinds() {
        var chosen: AnalysisKind? = null
        setContent(
            state(more = listOf(AnalysisKind.Vocabulary), showMore = true),
            onKindClick = { chosen = it },
        )

        compose.onNodeWithText("Other kinds").assertIsDisplayed()
        compose.onNodeWithText("Word").performClick()

        assertEquals(AnalysisKind.Vocabulary, chosen)
    }

    @Test
    fun moreAsksForTheSheet() {
        var asked = false
        setContent(state(more = listOf(AnalysisKind.Vocabulary)), onMoreClick = { asked = true })

        compose.onNodeWithText("More").performClick()

        assertTrue(asked)
    }

    @Test
    fun theQuestionNamesTheKindAndHasBothAnswers() {
        var confirmed = false
        var dismissed = false
        setContent(
            state(chips = listOf(AnalysisKind.Vocabulary), askFor = AnalysisKind.Vocabulary),
            onAskConfirm = { confirmed = true },
            onAskDismiss = { dismissed = true },
        )

        compose.onNodeWithText("Switch to Word?").assertIsDisplayed()
        compose.onNodeWithText("Your changes to this draft will be lost.").assertIsDisplayed()

        compose.onNodeWithText("Keep editing").performClick()
        assertTrue(dismissed)
        compose.onNodeWithText("Switch").performClick()
        assertTrue(confirmed)
    }

    /** A locked draft, or no draft: the screens place the chips anyway, and nothing must be drawn. */
    @Test
    fun nothingIsDrawnWhenTheChipsAreHidden() {
        setContent(state(chips = listOf(AnalysisKind.Vocabulary)).copy(visible = false))

        compose.onAllNodesWithText("Event").assertCountEquals(0)
        compose.onAllNodesWithText("Word").assertCountEquals(0)
    }

    @Test
    fun theChipsFitANarrowScreenWithLargeText() {
        setContent(
            state(chips = listOf(AnalysisKind.Vocabulary)),
            size = Screen.Compact,
            fontScale = LARGE_FONT_SCALE,
        )

        compose.onNodeWithText("Event").assertIsDisplayed()
        compose.onNodeWithText("Word").assertIsDisplayed()
    }

    private fun state(
        chips: List<AnalysisKind> = emptyList(),
        more: List<AnalysisKind> = emptyList(),
        askFor: AnalysisKind? = null,
        showMore: Boolean = false,
    ) = KindSwitcherUiState(
        choices = KindChoices(current = AnalysisKind.Calendar, chips = chips, more = more),
        visible = true,
        askFor = askFor,
        showMore = showMore,
    )

    private fun setContent(
        uiState: KindSwitcherUiState,
        size: DpSize = Screen.Default,
        fontScale: Float = 1f,
        onKindClick: (AnalysisKind) -> Unit = {},
        onMoreClick: () -> Unit = {},
        onAskConfirm: () -> Unit = {},
        onAskDismiss: () -> Unit = {},
    ) = compose.setRemnaContent(size = size, fontScale = fontScale) {
        KindSwitcherContent(
            uiState = uiState,
            onKindClick = onKindClick,
            onMoreClick = onMoreClick,
            onMoreDismiss = {},
            onAskConfirm = onAskConfirm,
            onAskDismiss = onAskDismiss,
        )
    }
}
