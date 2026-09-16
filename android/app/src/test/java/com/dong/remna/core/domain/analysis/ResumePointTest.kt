package com.dong.remna.core.domain.analysis

import com.dong.remna.core.domain.calendar.CalendarDraft
import com.dong.remna.core.domain.vocabulary.VocabularyCard
import com.dong.remna.core.domain.vocabulary.VocabularyDraft
import org.junit.Assert.assertEquals
import org.junit.Test

/** PLAN.md → "Restore on launch", asserted rather than trusted to the navigation layer. */
class ResumePointTest {

    private val screenshot = PendingScreenshot(
        uri = "file:///cache/screenshots/a.png",
        name = "a.png",
        mimeType = ScreenshotMimeType.Png,
        idempotencyKey = "550e8400-e29b-41d4-a716-446655440000",
    )

    private val calendar = DraftAnalysis.Calendar(
        analysisId = "analysis-1",
        expiresAt = "2026-09-10T00:00:00.000Z",
        draft = CalendarDraft(title = "Team planning", timeZone = "Asia/Ho_Chi_Minh"),
    )

    private val vocabulary = DraftAnalysis.Vocabulary(
        analysisId = "analysis-2",
        expiresAt = "2026-09-10T00:00:00.000Z",
        draft = VocabularyDraft(sourceSentence = "The deal fell through."),
    )

    @Test
    fun `an empty flow has nothing to resume`() {
        assertEquals(ResumePoint.None, resumePointOf(PersistedFlow()))
    }

    @Test
    fun `a staged screenshot with no analysis resumes at Preview`() {
        assertEquals(ResumePoint.Preview, resumePointOf(PersistedFlow(pendingScreenshot = screenshot)))
    }

    @Test
    fun `a calendar analysis resumes at the draft form`() {
        val flow = PersistedFlow(pendingScreenshot = screenshot, analysis = calendar)
        assertEquals(ResumePoint.Draft, resumePointOf(flow))
    }

    @Test
    fun `a vocabulary analysis with no word chosen resumes at word choice`() {
        val flow = PersistedFlow(pendingScreenshot = screenshot, analysis = vocabulary)
        assertEquals(ResumePoint.ChooseWord, resumePointOf(flow))
    }

    @Test
    fun `a vocabulary analysis whose word is chosen resumes at the card`() {
        val flow = PersistedFlow(
            pendingScreenshot = screenshot,
            analysis = vocabulary,
            vocabularySelection = VocabularySelection(
                selectedTerm = "fall through",
                card = VocabularyCard(term = "fall through", definition = "to fail to happen"),
            ),
        )
        assertEquals(ResumePoint.ReviewWord, resumePointOf(flow))
    }
}
