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

    @Test
    fun `a kind the model saw is a chip, and More has nothing left to offer`() {
        val choices = kindChoicesOf(calendar(listOf(AnalysisKind.Vocabulary)))

        assertEquals(AnalysisKind.Calendar, choices.current)
        assertEquals(listOf(AnalysisKind.Vocabulary), choices.chips)
        assertEquals(emptyList<AnalysisKind>(), choices.more)
    }

    @Test
    fun `a kind the model did not see is under More`() {
        val choices = kindChoicesOf(calendar())

        assertEquals(emptyList<AnalysisKind>(), choices.chips)
        assertEquals(listOf(AnalysisKind.Vocabulary), choices.more)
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
        assertEquals(emptyList<AnalysisKind>(), choices.more)
    }
}
