package com.dong.remna.screens

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.DpSize
import com.dong.remna.core.common.segmentSentence
import com.dong.remna.core.domain.vocabulary.CandidateOrigin
import com.dong.remna.core.domain.vocabulary.VocabularyCandidate
import com.dong.remna.core.domain.vocabulary.VocabularyCard
import com.dong.remna.feature.draft.ui.vocabulary.ChooseWordScreen
import com.dong.remna.feature.draft.ui.vocabulary.ChooseWordUiState
import com.dong.remna.feature.draft.ui.vocabulary.TermProblem
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ChooseWordScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val proposal = candidate("proposal")
    private val skepticism = candidate("skepticism")
    private val quorum = candidate("quorum", CandidateOrigin.Typed)

    private val sentence = "The proposal was met with considerable skepticism."

    @Test
    fun eachWordInTheSentenceIsItsOwnTapTarget() {
        setScreen(state())

        compose.onNodeWithContentDescription("proposal").assertIsDisplayed()
        compose.onNodeWithContentDescription("skepticism").assertIsDisplayed()
        compose.onNodeWithText("Tap the word you meant. Remnas found 2 words in this sentence.").assertIsDisplayed()
    }

    @Test
    fun tappingAWordHandsBackThatCandidate() {
        var chosen: VocabularyCandidate? = null
        compose.setRemnaContent { ChooseWordScreen(uiState = state(), onChoose = { chosen = it }) }

        compose.onNodeWithContentDescription("skepticism").performClick()

        assertEquals(skepticism, chosen)
    }

    /**
     * The difference from Expo: a word already in the sentence must not get a chip as well.
     *
     * Only a tappable word inside the sentence carries a content description, so counting by
     * description separates the two.
     */
    @Test
    fun onlyAWordMissingFromTheSentenceGetsAChip() {
        setScreen(state(candidates = listOf(proposal, skepticism, quorum)))

        // Not in the sentence, so there is nowhere to tap for it: it needs a chip.
        compose.onAllNodesWithContentDescription("quorum").assertCountEquals(0)
        compose.onNodeWithText("quorum").assertIsDisplayed()

        // In the sentence, so it is tappable there and appears exactly once.
        compose.onNodeWithContentDescription("proposal").assertIsDisplayed()
        compose.onAllNodesWithText("proposal").assertCountEquals(1)
    }

    @Test
    fun continueIsDeadUntilAWordIsChosen() {
        setScreen(state())

        compose.onNodeWithText("Continue").assertIsNotEnabled()
    }

    @Test
    fun continueComesAliveOnceAWordIsChosen() {
        setScreen(state(selected = skepticism))

        compose.onNodeWithText("Continue").assertIsEnabled()
        compose.onNodeWithText("SELECTED").assertIsDisplayed()
        compose.onNodeWithText("A definition of skepticism.").assertIsDisplayed()
    }

    @Test
    fun theTypedWordReachesLookUp() {
        val typed = mutableListOf<String>()
        var lookUps = 0
        compose.setRemnaContent {
            ChooseWordScreen(
                uiState = state(),
                onTypedTermChange = { typed += it },
                onLookUp = { lookUps++ },
            )
        }

        compose.onNodeWithContentDescription("Type another word").performTextInput("qu")
        compose.onNodeWithText("Look up").performClick()

        // `contains`, not an exact list: the state here never changes, so the field re-emits its own
        // empty value when it recomposes. What matters is that the typed text reached the handler.
        assertTrue(typed.toString(), typed.contains("qu"))
        assertEquals(1, lookUps)
    }

    @Test
    fun anEmptyFieldSaysWhatToDo() {
        setScreen(state(termProblem = TermProblem.Empty))

        compose.onNodeWithText("Type the word you want to save.").assertIsDisplayed()
    }

    @Test
    fun aWordTheServerCouldNotSelectSendsTheUserBackToTheSentence() {
        setScreen(state(termProblem = TermProblem.NotSelected))

        compose.onNodeWithText("Remnas could not select that word. Pick one above instead.").assertIsDisplayed()
    }

    @Test
    fun bothActionsStayOnScreenOnANarrowPhone() {
        setScreen(state(selected = skepticism), size = Screen.Compact)

        compose.onNodeWithText("Discard").assertIsDisplayed()
        compose.onNodeWithText("Continue").assertIsDisplayed()
    }

    @Test
    fun bothActionsStayOnScreenAtTheLargeFontSize() {
        setScreen(state(selected = skepticism), size = Screen.Compact, fontScale = LARGE_FONT_SCALE)

        compose.onNodeWithText("Discard").assertIsDisplayed()
        compose.onNodeWithText("Continue").assertIsDisplayed()
    }

    /** In the demo, the sentence of the screen is in the demo header, and it shows one time. */
    @Test
    fun aSampleShowsTheDemoHeader() {
        setScreen(state().copy(isSample = true))

        compose.onNodeWithText("Demo · step 2 of 4").assertIsDisplayed()
        compose.onNodeWithText("Skip").assertIsDisplayed()
        compose.onNodeWithText("Tap the word you meant. Remnas found 2 words in this sentence.").assertIsDisplayed()
    }

    private fun state(
        candidates: List<VocabularyCandidate> = listOf(proposal, skepticism),
        selected: VocabularyCandidate? = null,
        termProblem: TermProblem? = null,
    ): ChooseWordUiState {
        val segmentation = segmentSentence(sentence, candidates)
        return ChooseWordUiState(
            sourceSentence = sentence,
            segments = segmentation.segments,
            unmatched = segmentation.unmatched,
            candidateCount = candidates.size,
            selected = selected,
            termProblem = termProblem,
        )
    }

    private fun setScreen(uiState: ChooseWordUiState, size: DpSize = Screen.Default, fontScale: Float = 1f) =
        compose.setRemnaContent(size = size, fontScale = fontScale) { ChooseWordScreen(uiState = uiState) }

    private fun candidate(term: String, origin: CandidateOrigin = CandidateOrigin.Detected) = VocabularyCandidate(
        card = VocabularyCard(term = term, definition = "A definition of $term."),
        surfaceForm = term,
        origin = origin,
    )
}
