package com.dong.remna.core.domain.analysis

import com.dong.remna.core.domain.calendar.CalendarDraft
import com.dong.remna.core.domain.vocabulary.VocabularyDraft
import org.junit.Assert.assertEquals
import org.junit.Test

class KindChoicesTest {

    private fun calendar(alternatives: List<AnalysisKind> = emptyList()) = DraftAnalysis.Calendar(
        analysisId = "analysis-1",
        expiresAt = "2026-09-10T00:00:00.000Z",
        alternativeKinds = alternatives,
        draft = CalendarDraft(title = "Team planning", timeZone = "UTC"),
    )

    /** Every kind is on the screen one time: as the current one, as a chip, or under More. */
    @Test
    fun `a kind the model saw is a chip, and More has the kinds it did not see`() {
        val choices = kindChoicesOf(calendar(listOf(AnalysisKind.Vocabulary)))

        assertEquals(AnalysisKind.Calendar, choices.current)
        assertEquals(listOf(AnalysisKind.Vocabulary), choices.chips)
        assertEquals(AnalysisKind.entries - AnalysisKind.Calendar - AnalysisKind.Vocabulary, choices.more)
    }

    @Test
    fun `a kind the model did not see is under More`() {
        val choices = kindChoicesOf(calendar())

        assertEquals(emptyList<AnalysisKind>(), choices.chips)
        assertEquals(AnalysisKind.entries - AnalysisKind.Calendar, choices.more)
    }

    /** With a chip for every other kind, the More chip has nothing to show. */
    @Test
    fun `More is empty when the model saw every other kind`() {
        val others = AnalysisKind.entries - AnalysisKind.Calendar

        val choices = kindChoicesOf(calendar(others))

        assertEquals(others, choices.chips)
        assertEquals(emptyList<AnalysisKind>(), choices.more)
    }

    /** The server never lists the current kind or a kind twice, but a stored flow is not the server. */
    @Test
    fun `the current kind and a repeated kind are never offered`() {
        val analysis = DraftAnalysis.Vocabulary(
            analysisId = "analysis-2",
            expiresAt = "2026-09-10T00:00:00.000Z",
            alternativeKinds = listOf(AnalysisKind.Vocabulary, AnalysisKind.Calendar, AnalysisKind.Calendar),
            draft = VocabularyDraft(sourceSentence = "The deal fell through."),
        )

        val choices = kindChoicesOf(analysis)

        assertEquals(AnalysisKind.Vocabulary, choices.current)
        assertEquals(listOf(AnalysisKind.Calendar), choices.chips)
        assertEquals(AnalysisKind.entries - AnalysisKind.Vocabulary - AnalysisKind.Calendar, choices.more)
    }
}
