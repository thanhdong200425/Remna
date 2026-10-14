package com.dong.remna.core.data.analysis

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.analysis.AnalyzeOutcome
import com.dong.remna.core.domain.analysis.DraftAnalysis
import com.dong.remna.core.domain.calendar.CalendarField
import com.dong.remna.core.domain.calendar.CalendarWarning
import com.dong.remna.core.domain.contact.ContactCard
import com.dong.remna.core.domain.note.NoteDraft
import com.dong.remna.core.domain.place.PlaceCard
import com.dong.remna.core.domain.reminder.ReminderCard
import com.dong.remna.core.domain.task.TaskCard
import com.dong.remna.core.domain.vocabulary.CandidateOrigin
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Real response bodies, copied from what `analysis.service.ts` assembles, decoded end to end.
 *
 * The `Json` here is configured exactly as `NetworkModule` provides it — a test that decodes with
 * different settings proves nothing about the app.
 */
class AnalyzeResponseMapperTest {

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
    }

    private fun decode(body: String): AppResult<AnalyzeOutcome> =
        json.decodeFromString(AnalyzeResponseDto.serializer(), body).toAnalyzeOutcome(json)

    private fun outcomeOf(body: String): AnalyzeOutcome = (decode(body) as AppResult.Success).data

    @Test
    fun `a calendar draft decodes with its review flags and warnings`() {
        val outcome = outcomeOf(
            """
            {
              "outcome": "draft",
              "kind": "calendar",
              "reused": false,
              "analysisId": "an_1",
              "expiresAt": "2026-09-10T03:00:00.000Z",
              "draft": {
                "title": "Team planning",
                "startDate": "2026-09-10",
                "startTime": "09:00",
                "endDate": "2026-09-10",
                "endTime": "10:00",
                "timeZone": "Asia/Ho_Chi_Minh",
                "location": null,
                "notes": null,
                "reminderMinutesBeforeStart": 15,
                "needsReviewFields": ["endTime"],
                "warnings": ["multiple_events"]
              }
            }
            """.trimIndent(),
        )

        val analysis = (outcome as AnalyzeOutcome.Draft).analysis as DraftAnalysis.Calendar
        assertEquals("an_1", analysis.analysisId)
        assertEquals("Team planning", analysis.draft.title)
        assertEquals("Asia/Ho_Chi_Minh", analysis.draft.timeZone)
        assertEquals(15, analysis.draft.reminderMinutesBeforeStart)
        assertEquals(listOf(CalendarField.EndTime), analysis.draft.needsReviewFields)
        assertEquals(listOf(CalendarWarning.MultipleEvents), analysis.draft.warnings)
    }

    /**
     * The one reshaping in this file: the wire candidate is flat, the domain candidate holds a
     * `VocabularyCard`. If this breaks, word choice shows a card with no definition.
     */
    @Test
    fun `a vocabulary draft folds each flat candidate into a card`() {
        val outcome = outcomeOf(
            """
            {
              "outcome": "draft",
              "kind": "vocabulary",
              "reused": true,
              "analysisId": "an_2",
              "expiresAt": "2026-09-10T03:00:00.000Z",
              "draft": {
                "sourceSentence": "The deal fell through at the last minute.",
                "selectedTerm": null,
                "candidates": [
                  {
                    "term": "fall through",
                    "surfaceForm": "fell through",
                    "definition": "to fail to happen",
                    "partOfSpeech": "phrasal verb",
                    "pronunciation": null,
                    "example": "Our plans fell through.",
                    "origin": "detected"
                  }
                ]
              }
            }
            """.trimIndent(),
        )

        val analysis = (outcome as AnalyzeOutcome.Draft).analysis as DraftAnalysis.Vocabulary
        assertTrue(analysis.reused)
        val candidate = analysis.draft.candidates.single()
        assertEquals("fell through", candidate.surfaceForm)
        assertEquals(CandidateOrigin.Detected, candidate.origin)
        assertEquals("fall through", candidate.card.term)
        assertEquals("to fail to happen", candidate.card.definition)
        assertEquals("phrasal verb", candidate.card.partOfSpeech)
        assertEquals("Our plans fell through.", candidate.card.example)
    }

    @Test
    fun `an existing item keeps only its id and kind`() {
        val outcome = outcomeOf(
            """
            {
              "outcome": "existing_item",
              "kind": "calendar",
              "reused": true,
              "item": {
                "id": "cal_9",
                "title": "Team planning",
                "startAt": "2026-09-10T02:00:00.000Z",
                "endAt": "2026-09-10T03:00:00.000Z",
                "timeZone": "Asia/Ho_Chi_Minh",
                "androidCalendarId": "1",
                "androidEventId": "42",
                "createdAt": "2026-09-09T02:00:00.000Z",
                "screenshot": { "url": "/api/items/cal_9/screenshot", "accessToken": "abc" }
              }
            }
            """.trimIndent(),
        )

        assertEquals(AnalyzeOutcome.ExistingItem(AnalysisKind.Calendar, "cal_9"), outcome)
    }

    @Test
    fun `a vocabulary existing item routes to the vocabulary detail screen`() {
        val outcome = outcomeOf(
            """
            { "outcome": "existing_item", "kind": "vocabulary", "reused": true, "item": { "id": "voc_3" } }
            """.trimIndent(),
        )

        assertEquals(AnalyzeOutcome.ExistingItem(AnalysisKind.Vocabulary, "voc_3"), outcome)
    }

    @Test
    fun `a draft with no analysisId is a failure, not a half-built flow`() {
        val result = decode(
            """
            { "outcome": "draft", "kind": "calendar", "expiresAt": "x", "draft": { "timeZone": "UTC" } }
            """.trimIndent(),
        )

        assertTrue(result is AppResult.Failure)
    }

    @Test
    fun `a calendar draft missing its timeZone is a failure`() {
        val result = decode(
            """
            { "outcome": "draft", "kind": "calendar", "analysisId": "an_3", "expiresAt": "x", "draft": {} }
            """.trimIndent(),
        )

        assertTrue(result is AppResult.Failure)
    }

    @Test
    fun `an outcome the app does not know is a failure rather than a guess`() {
        val result = decode("""{ "outcome": "queued", "kind": "calendar" }""")

        assertTrue(result is AppResult.Failure)
    }

    /**
     * The backend adds fields without asking the client first — `reused` itself was one. A response
     * carrying something unmapped must decode, or every deploy breaks the app.
     */
    @Test
    fun `unknown fields are ignored`() {
        val outcome = outcomeOf(
            """
            {
              "outcome": "draft",
              "kind": "calendar",
              "analysisId": "an_4",
              "expiresAt": "2026-09-10T03:00:00.000Z",
              "somethingNew": { "nested": true },
              "draft": { "timeZone": "UTC", "needsReviewFields": [], "warnings": [], "modelNotes": "hi" }
            }
            """.trimIndent(),
        )

        assertEquals("an_4", (outcome as AnalyzeOutcome.Draft).analysis.analysisId)
    }

    // --- the kind switch ------------------------------------------------------------------------

    private fun calendarDraftBody(extra: String = "") = """
        {
          "outcome": "draft",
          "kind": "calendar",
          "analysisId": "an_1",
          "expiresAt": "2026-09-10T03:00:00.000Z",
          "draft": { "title": "Team planning", "timeZone": "Asia/Ho_Chi_Minh" }
          $extra
        }
    """.trimIndent()

    @Test
    fun `a draft carries the kinds it can switch to`() {
        val outcome = outcomeOf(calendarDraftBody(""", "alternativeKinds": ["vocabulary"]"""))

        val analysis = (outcome as AnalyzeOutcome.Draft).analysis
        assertEquals(listOf(AnalysisKind.Vocabulary), analysis.alternativeKinds)
    }

    /** What a backend from before the switch sends, and what an old stored flow holds. */
    @Test
    fun `a draft with no alternativeKinds has none`() {
        val analysis = (outcomeOf(calendarDraftBody()) as AnalyzeOutcome.Draft).analysis

        assertEquals(emptyList<AnalysisKind>(), analysis.alternativeKinds)
    }

    /** A newer backend can name a kind this app version cannot draw. The draft is still usable. */
    @Test
    fun `a kind this app does not know is left out of the alternatives`() {
        val outcome = outcomeOf(calendarDraftBody(""", "alternativeKinds": ["recipe", "vocabulary"]"""))

        val analysis = (outcome as AnalyzeOutcome.Draft).analysis
        assertEquals(listOf(AnalysisKind.Vocabulary), analysis.alternativeKinds)
    }

    @Test
    fun `a kind switch answer decodes to the draft`() {
        val dto = json.decodeFromString(AnalyzeResponseDto.serializer(), calendarDraftBody())

        val result = dto.toDraftAnalysis(json)

        val analysis = (result as AppResult.Success).data as DraftAnalysis.Calendar
        assertEquals("an_1", analysis.analysisId)
        assertEquals("Team planning", analysis.draft.title)
    }

    /** The server refuses a switch for a confirmed analysis, so a saved item here is a broken answer. */
    @Test
    fun `a kind switch answer that is not a draft is a failure`() {
        val dto = json.decodeFromString(
            AnalyzeResponseDto.serializer(),
            """{ "outcome": "existing_item", "kind": "calendar", "item": { "id": "cal_1" } }""",
        )

        assertTrue(dto.toDraftAnalysis(json) is AppResult.Failure)
    }

    @Test
    fun `each kind has the name the server uses`() {
        assertEquals("calendar", AnalysisKind.Calendar.wireName())
        assertEquals("vocabulary", AnalysisKind.Vocabulary.wireName())
        assertEquals("place", AnalysisKind.Place.wireName())
        assertEquals("contact", AnalysisKind.Contact.wireName())
        assertEquals("task", AnalysisKind.Task.wireName())
        assertEquals("reminder", AnalysisKind.Reminder.wireName())
        assertEquals("note", AnalysisKind.Note.wireName())
    }

    /** A new kind with no name here would send a switch the server does not know. */
    @Test
    fun `every kind has a name, and no two kinds share one`() {
        val names = AnalysisKind.entries.map { it.wireName() }

        assertEquals(AnalysisKind.entries.size, names.toSet().size)
    }

    // --- task and reminder ----------------------------------------------------------------------

    /** The time zone of the draft comes along: the due date and time are wall-clock values in it. */
    @Test
    fun `a task draft maps its candidates and its time zone`() {
        val outcome = outcomeOf(
            """
            {
              "outcome": "draft",
              "kind": "task",
              "analysisId": "an_7",
              "expiresAt": "2026-09-10T03:00:00.000Z",
              "draft": {
                "candidates": [
                  { "title": "Send the report", "dueDate": "2026-10-16", "dueTime": null, "note": null },
                  { "title": "Buy milk", "dueDate": null, "dueTime": null, "note": "Two bottles" }
                ],
                "timeZone": "Asia/Ho_Chi_Minh"
              },
              "alternativeKinds": ["reminder"]
            }
            """.trimIndent(),
        )

        val analysis = (outcome as AnalyzeOutcome.Draft).analysis as DraftAnalysis.Task
        assertEquals(AnalysisKind.Task, analysis.kind)
        assertEquals(listOf(AnalysisKind.Reminder), analysis.alternativeKinds)
        assertEquals("Asia/Ho_Chi_Minh", analysis.draft.timeZone)
        assertEquals(TaskCard(title = "Send the report", dueDate = "2026-10-16"), analysis.draft.card)
        assertEquals("Two bottles", analysis.draft.candidates[1].note)
    }

    /** A switch from a task can find no time. The review screen asks the user for it. */
    @Test
    fun `a reminder draft can miss its time`() {
        val outcome = outcomeOf(
            """
            {
              "outcome": "draft",
              "kind": "reminder",
              "analysisId": "an_8",
              "expiresAt": "2026-09-10T03:00:00.000Z",
              "draft": {
                "candidates": [{ "title": "Pay rent", "date": "2026-10-17", "time": null, "note": null }],
                "timeZone": "Asia/Ho_Chi_Minh"
              }
            }
            """.trimIndent(),
        )

        val analysis = (outcome as AnalyzeOutcome.Draft).analysis as DraftAnalysis.Reminder
        assertEquals(ReminderCard(title = "Pay rent", date = "2026-10-17"), analysis.draft.card)
    }

    @Test
    fun `a task draft with no time zone is a failure`() {
        val body = """
            {
              "outcome": "draft",
              "kind": "task",
              "analysisId": "an_9",
              "expiresAt": "2026-09-10T03:00:00.000Z",
              "draft": { "candidates": [{ "title": "Buy milk", "dueDate": null, "dueTime": null, "note": null }] }
            }
        """.trimIndent()

        assertTrue(decode(body) is AppResult.Failure)
    }

    // --- place ----------------------------------------------------------------------------------

    private fun placeDraftBody(candidates: String) = """
        {
          "outcome": "draft",
          "kind": "place",
          "analysisId": "an_5",
          "expiresAt": "2026-09-10T03:00:00.000Z",
          "draft": { "candidates": $candidates },
          "alternativeKinds": ["calendar"]
        }
    """.trimIndent()

    /** The first place is the main one of the server. The app starts on it. */
    @Test
    fun `a place draft maps its candidates, the main one first`() {
        val outcome = outcomeOf(
            placeDraftBody(
                """[
                  { "name": "Cafe Lumen", "address": "12 Hang Bac, Hanoi", "note": "Egg coffee" },
                  { "name": null, "address": "27 Nguyen Trai Street", "note": null }
                ]""",
            ),
        )

        val analysis = (outcome as AnalyzeOutcome.Draft).analysis as DraftAnalysis.Place
        assertEquals(AnalysisKind.Place, analysis.kind)
        assertEquals("an_5", analysis.analysisId)
        assertEquals(listOf(AnalysisKind.Calendar), analysis.alternativeKinds)
        assertEquals(
            listOf(
                PlaceCard(name = "Cafe Lumen", address = "12 Hang Bac, Hanoi", note = "Egg coffee"),
                PlaceCard(name = null, address = "27 Nguyen Trai Street", note = null),
            ),
            analysis.draft.candidates,
        )
        assertEquals(0, analysis.draft.selected)
        assertEquals("Cafe Lumen", analysis.draft.card.name)
    }

    /** The review screen needs a place to show. The server never sends this, so it is a failure. */
    @Test
    fun `a place draft with no candidate is a failure`() {
        assertTrue(decode(placeDraftBody("[]")) is AppResult.Failure)
    }

    @Test
    fun `place is read from alternativeKinds`() {
        val outcome = outcomeOf(calendarDraftBody(""", "alternativeKinds": ["place", "vocabulary"]"""))

        val analysis = (outcome as AnalyzeOutcome.Draft).analysis
        assertEquals(listOf(AnalysisKind.Place, AnalysisKind.Vocabulary), analysis.alternativeKinds)
    }

    // --- contact --------------------------------------------------------------------------------

    private fun contactDraftBody(candidates: String) = """
        {
          "outcome": "draft",
          "kind": "contact",
          "analysisId": "an_6",
          "expiresAt": "2026-09-10T03:00:00.000Z",
          "draft": { "candidates": $candidates },
          "alternativeKinds": ["place"]
        }
    """.trimIndent()

    /** Invented values. The phone numbers are not real, and the domain is example.com. */
    @Test
    fun `a contact draft maps phones and emails, the main contact first`() {
        val outcome = outcomeOf(
            contactDraftBody(
                """[
                  { "name": "Anna Tran", "company": "Northwind Studio", "jobTitle": null,
                    "phones": ["+84 90 555 0101", "+84 24 555 0102"], "emails": ["anna@example.com"] },
                  { "name": "Minh Le", "company": null, "jobTitle": null, "phones": [], "emails": ["minh@example.com"] }
                ]""",
            ),
        )

        val analysis = (outcome as AnalyzeOutcome.Draft).analysis as DraftAnalysis.Contact
        assertEquals(AnalysisKind.Contact, analysis.kind)
        assertEquals(listOf(AnalysisKind.Place), analysis.alternativeKinds)
        assertEquals(
            ContactCard(
                name = "Anna Tran",
                company = "Northwind Studio",
                phones = listOf("+84 90 555 0101", "+84 24 555 0102"),
                emails = listOf("anna@example.com"),
            ),
            analysis.draft.card,
        )
        assertEquals(listOf("minh@example.com"), analysis.draft.candidates[1].emails)
    }

    @Test
    fun `a contact draft with no candidate is a failure`() {
        assertTrue(decode(contactDraftBody("[]")) is AppResult.Failure)
    }

    // --- note -----------------------------------------------------------------------------------

    private fun noteDraftBody(draft: String) = """
        {
          "outcome": "draft",
          "kind": "note",
          "analysisId": "an_9",
          "expiresAt": "2026-09-10T03:00:00.000Z",
          "draft": $draft,
          "alternativeKinds": []
        }
    """.trimIndent()

    /** A note has one card and no list of candidates. The line breaks of the text stay. */
    @Test
    fun `a note draft maps its title, its text and its links`() {
        val outcome = outcomeOf(
            noteDraftBody(
                """{
                  "title": "Overnight oats",
                  "text": "½ cup oats\n½ cup milk",
                  "links": ["https://example.com/overnight-oats"]
                }""",
            ),
        )

        val analysis = (outcome as AnalyzeOutcome.Draft).analysis as DraftAnalysis.Note
        assertEquals(AnalysisKind.Note, analysis.kind)
        assertEquals("an_9", analysis.analysisId)
        assertEquals(emptyList<AnalysisKind>(), analysis.alternativeKinds)
        assertEquals(
            NoteDraft(
                title = "Overnight oats",
                text = "½ cup oats\n½ cup milk",
                links = listOf("https://example.com/overnight-oats"),
            ),
            analysis.draft,
        )
    }

    @Test
    fun `a note draft with no title and no link is read`() {
        val outcome = outcomeOf(noteDraftBody("""{ "title": null, "text": "Wi-Fi: lumen2026", "links": [] }"""))

        val analysis = (outcome as AnalyzeOutcome.Draft).analysis as DraftAnalysis.Note
        assertEquals(NoteDraft(text = "Wi-Fi: lumen2026"), analysis.draft)
    }

    @Test
    fun `a note draft of another shape is a failure`() {
        assertTrue(
            decode(noteDraftBody("""{ "title": null, "text": "a", "links": "example.com" }""")) is AppResult.Failure,
        )
    }

    @Test
    fun `an existing note item keeps its id and its kind`() {
        val outcome = outcomeOf("""{ "outcome": "existing_item", "kind": "note", "item": { "id": "note_1" } }""")

        assertEquals(AnalyzeOutcome.ExistingItem(kind = AnalysisKind.Note, itemId = "note_1"), outcome)
    }

    /** The same screenshot again: the server answers with the place that is saved already. */
    @Test
    fun `an existing place item keeps its id and its kind`() {
        val outcome = outcomeOf("""{ "outcome": "existing_item", "kind": "place", "item": { "id": "place_1" } }""")

        assertEquals(AnalyzeOutcome.ExistingItem(kind = AnalysisKind.Place, itemId = "place_1"), outcome)
    }
}
