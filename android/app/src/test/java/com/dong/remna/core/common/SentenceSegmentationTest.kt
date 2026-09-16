package com.dong.remna.core.common

import com.dong.remna.core.domain.vocabulary.CandidateOrigin
import com.dong.remna.core.domain.vocabulary.VocabularyCandidate
import com.dong.remna.core.domain.vocabulary.VocabularyCard
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Port of `expo/src/lib/__tests__/candidate-highlighting-test.ts`, case for case.
 *
 * The two length-changing cases are the reason the offsets map exists. Turkish "İ" lowercases to
 * "i" plus a combining dot, so an index found in the lowered text is one character further along
 * than the same index in the original — and slicing with it would move every later highlight.
 */
class SentenceSegmentationTest {

    private val sentence = "The proposal was met with considerable skepticism."

    @Test
    fun `splits the sentence into text and candidate segments in reading order`() {
        val result = segmentSentence(sentence, listOf(candidate("proposal"), candidate("skepticism")))

        assertEquals(
            listOf(
                SentenceSegment.Text("The "),
                SentenceSegment.Candidate("proposal", candidate("proposal")),
                SentenceSegment.Text(" was met with considerable "),
                SentenceSegment.Candidate("skepticism", candidate("skepticism")),
                SentenceSegment.Text("."),
            ),
            result.segments,
        )
        assertEquals(emptyList<VocabularyCandidate>(), result.unmatched)
    }

    @Test
    fun `matches case-insensitively while preserving the original casing`() {
        val result = segmentSentence("Proposal accepted.", listOf(candidate("proposal")))

        assertEquals("Proposal", (result.segments.first() as SentenceSegment.Candidate).value)
    }

    @Test
    fun `keeps spans aligned when lowercasing changes the sentence length`() {
        val result = segmentSentence("The İstanbul proposal was rejected.", listOf(candidate("proposal")))

        assertEquals(
            listOf(
                SentenceSegment.Text("The İstanbul "),
                SentenceSegment.Candidate("proposal", candidate("proposal")),
                SentenceSegment.Text(" was rejected."),
            ),
            result.segments,
        )
    }

    @Test
    fun `highlights a candidate whose own surface form lowercases longer`() {
        val istanbul = VocabularyCandidate(
            card = VocabularyCard(term = "Istanbul", definition = "A city in Turkey."),
            surfaceForm = "İstanbul",
            origin = CandidateOrigin.Detected,
        )

        val result = segmentSentence("Visiting İstanbul in May.", listOf(istanbul))

        assertEquals(
            listOf(
                SentenceSegment.Text("Visiting "),
                SentenceSegment.Candidate("İstanbul", istanbul),
                SentenceSegment.Text(" in May."),
            ),
            result.segments,
        )
    }

    @Test
    fun `matches whole words only, so a longer word is not highlighted inside`() {
        val result = segmentSentence("The boardroom faced the board.", listOf(candidate("board")))

        val candidates = result.segments.filterIsInstance<SentenceSegment.Candidate>()
        assertEquals(1, candidates.size)
        assertEquals(SentenceSegment.Text("The boardroom faced the "), result.segments.first())
    }

    @Test
    fun `never lets two candidates claim the same occurrence`() {
        val first = candidate("board")
        val second = VocabularyCandidate(
            card = VocabularyCard(term = "plank", definition = "A long flat piece of wood."),
            surfaceForm = "board",
            origin = CandidateOrigin.Detected,
        )

        val result = segmentSentence("A board and a board.", listOf(first, second))

        assertEquals(2, result.segments.filterIsInstance<SentenceSegment.Candidate>().size)
        assertEquals(emptyList<VocabularyCandidate>(), result.unmatched)
    }

    @Test
    fun `returns a candidate absent from the sentence as unmatched`() {
        val missing = candidate("serendipity")

        val result = segmentSentence(sentence, listOf(candidate("proposal"), missing))

        assertEquals(listOf(missing), result.unmatched)
        assertEquals(1, result.segments.filterIsInstance<SentenceSegment.Candidate>().size)
    }

    @Test
    fun `falls back to unmatched candidates when there is no sentence`() {
        val result = segmentSentence(null, listOf(candidate("proposal")))

        assertEquals(emptyList<SentenceSegment>(), result.segments)
        assertEquals(listOf(candidate("proposal")), result.unmatched)
    }

    @Test
    fun `returns the whole sentence as one text segment with no candidates`() {
        val result = segmentSentence(sentence, emptyList())

        assertEquals(listOf(SentenceSegment.Text(sentence)), result.segments)
        assertEquals(emptyList<VocabularyCandidate>(), result.unmatched)
    }

    private fun candidate(term: String) = VocabularyCandidate(
        card = VocabularyCard(term = term, definition = "A definition of $term."),
        surfaceForm = term,
        origin = CandidateOrigin.Detected,
    )
}
