package com.dong.remna.core.domain.analysis

import com.dong.remna.core.domain.calendar.CalendarDraft
import com.dong.remna.core.domain.contact.ContactCard
import com.dong.remna.core.domain.contact.ContactDraft
import com.dong.remna.core.domain.note.NoteDraft
import com.dong.remna.core.domain.place.PlaceCard
import com.dong.remna.core.domain.place.PlaceDraft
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
    fun `a note analysis resumes at the note review`() {
        val note = DraftAnalysis.Note(
            analysisId = "analysis-9",
            expiresAt = "2026-09-10T00:00:00.000Z",
            draft = NoteDraft(text = "Wi-Fi: lumen2026"),
        )

        assertEquals(
            ResumePoint.ReviewNote,
            resumePointOf(PersistedFlow(pendingScreenshot = screenshot, analysis = note)),
        )
        // A switch with no answer yet comes first for every kind.
        assertEquals(
            ResumePoint.SwitchKind,
            resumePointOf(PersistedFlow(analysis = note, pendingKindSwitch = AnalysisKind.Calendar)),
        )
    }

    /** A place draft has one screen. The chosen place and the edits are inside the draft. */
    @Test
    fun `a place analysis resumes at the place review`() {
        val place = DraftAnalysis.Place(
            analysisId = "analysis-3",
            expiresAt = "2026-09-10T00:00:00.000Z",
            draft = PlaceDraft(candidates = listOf(PlaceCard(name = "Cafe Lumen"))),
        )

        assertEquals(
            ResumePoint.ReviewPlace,
            resumePointOf(PersistedFlow(pendingScreenshot = screenshot, analysis = place)),
        )
        // A switch with no answer yet comes first for every kind.
        assertEquals(
            ResumePoint.SwitchKind,
            resumePointOf(PersistedFlow(analysis = place, pendingKindSwitch = AnalysisKind.Calendar)),
        )
    }

    @Test
    fun `a contact analysis resumes at the contact review`() {
        val contact = DraftAnalysis.Contact(
            analysisId = "analysis-4",
            expiresAt = "2026-09-10T00:00:00.000Z",
            draft = ContactDraft(candidates = listOf(ContactCard(name = "Anna Tran", phones = listOf("090 555 0101")))),
        )

        assertEquals(
            ResumePoint.ReviewContact,
            resumePointOf(PersistedFlow(pendingScreenshot = screenshot, analysis = contact)),
        )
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

    /**
     * Until the switch has an answer, the app does not know which kind the server holds. Opening
     * either draft screen would let the user confirm a draft the server may have replaced.
     */
    @Test
    fun `a pending kind switch resumes at the switch screen, whatever the draft is`() {
        val event = PersistedFlow(
            pendingScreenshot = screenshot,
            analysis = calendar,
            pendingKindSwitch = AnalysisKind.Vocabulary,
        )
        assertEquals(ResumePoint.SwitchKind, resumePointOf(event))

        val word = PersistedFlow(
            pendingScreenshot = screenshot,
            analysis = vocabulary,
            vocabularySelection = VocabularySelection(
                selectedTerm = "fall through",
                card = VocabularyCard(term = "fall through", definition = "to fail to happen"),
            ),
            pendingKindSwitch = AnalysisKind.Calendar,
        )
        assertEquals(ResumePoint.SwitchKind, resumePointOf(word))
    }

    @Test
    fun `a pending kind with no draft is not a switch`() {
        val flow = PersistedFlow(pendingScreenshot = screenshot, pendingKindSwitch = AnalysisKind.Vocabulary)
        assertEquals(ResumePoint.Preview, resumePointOf(flow))
    }
}
