package com.dong.remna.core.datastore

import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.analysis.DraftAnalysis
import com.dong.remna.core.domain.analysis.PendingFinalization
import com.dong.remna.core.domain.analysis.PendingScreenshot
import com.dong.remna.core.domain.analysis.PersistedFlow
import com.dong.remna.core.domain.analysis.SampleKind
import com.dong.remna.core.domain.analysis.ScreenshotMimeType
import com.dong.remna.core.domain.analysis.VocabularySelection
import com.dong.remna.core.domain.calendar.CalendarDraft
import com.dong.remna.core.domain.note.NoteDraft
import com.dong.remna.core.domain.place.PlaceCard
import com.dong.remna.core.domain.vocabulary.VocabularyCard
import com.dong.remna.core.domain.vocabulary.VocabularyDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Port of `expo/src/lib/__tests__/persisted-flow-test.ts`, case for case.
 *
 * The one Jest case with no counterpart is the v1→v2 legacy migration, which PLAN.md excludes from
 * the port — a fresh install has no legacy data. Its *other* half is here though: an analysis with
 * no `kind` is still dropped, because the migration is what used to rescue those.
 */
class PersistedFlowNormalizationTest {

    private val screenshotJson = """
        {
          "uri": "file:///cache/remna-calendar/a.png",
          "name": "a.png",
          "mimeType": "image/png",
          "idempotencyKey": "550e8400-e29b-41d4-a716-446655440000"
        }
    """.trimIndent()

    private val screenshot = PendingScreenshot(
        uri = "file:///cache/remna-calendar/a.png",
        name = "a.png",
        mimeType = ScreenshotMimeType.Png,
        idempotencyKey = "550e8400-e29b-41d4-a716-446655440000",
    )

    private val calendarAnalysisJson = """
        {
          "outcome": "draft",
          "kind": "calendar",
          "reused": false,
          "analysisId": "analysis-1",
          "expiresAt": "2026-09-05T00:00:00.000Z",
          "draft": { "title": "Team planning", "timeZone": "Asia/Ho_Chi_Minh" }
        }
    """.trimIndent()

    private val calendarAnalysis = DraftAnalysis.Calendar(
        reused = false,
        analysisId = "analysis-1",
        expiresAt = "2026-09-05T00:00:00.000Z",
        draft = CalendarDraft(title = "Team planning", timeZone = "Asia/Ho_Chi_Minh"),
    )

    private val vocabularyAnalysisJson = """
        {
          "outcome": "draft",
          "kind": "vocabulary",
          "reused": false,
          "analysisId": "analysis-1",
          "expiresAt": "2026-09-05T00:00:00.000Z",
          "draft": { "sourceSentence": null, "candidates": [], "selectedTerm": null }
        }
    """.trimIndent()

    private val vocabularyAnalysis = DraftAnalysis.Vocabulary(
        reused = false,
        analysisId = "analysis-1",
        expiresAt = "2026-09-05T00:00:00.000Z",
        draft = VocabularyDraft(),
    )

    private val selectionJson = """
        {
          "selectedTerm": "skepticism",
          "card": {
            "term": "skepticism",
            "definition": "An attitude of doubting.",
            "partOfSpeech": null,
            "pronunciation": null,
            "example": null
          }
        }
    """.trimIndent()

    private val selection = VocabularySelection(
        selectedTerm = "skepticism",
        card = VocabularyCard(term = "skepticism", definition = "An attitude of doubting."),
    )

    private val finalizationJson = """
        {
          "analysisId": "analysis-1",
          "androidCalendarId": "cal-1",
          "androidEventId": "event-1"
        }
    """.trimIndent()

    private val finalization = PendingFinalization(
        analysisId = "analysis-1",
        androidCalendarId = "cal-1",
        androidEventId = "event-1",
    )

    @Test
    fun `falls back to the empty flow for anything unusable`() {
        assertEquals(emptyFlow, normalizePersistedFlow(null as String?))
        assertEquals(emptyFlow, normalizePersistedFlow(""))
        assertEquals(emptyFlow, normalizePersistedFlow("not a flow"))
        assertEquals(emptyFlow, normalizePersistedFlow("\"not a flow\""))
        assertEquals(emptyFlow, normalizePersistedFlow("null"))
        assertEquals(emptyFlow, normalizePersistedFlow("{}"))
        assertEquals(PersistedFlow(), emptyFlow)
    }

    /**
     * A v1 payload predates the vocabulary action and carries no `kind`, so the draft dispatcher
     * would render neither branch if it survived. Its pending finalization goes with it, because
     * nothing is left to say the flow was a calendar one.
     */
    @Test
    fun `drops a legacy analysis that has no kind`() {
        val legacy = calendarAnalysisJson.replace(""""kind": "calendar",""", "")

        val flow = normalizePersistedFlow(
            """
            {
              "pendingScreenshot": $screenshotJson,
              "analysis": $legacy,
              "pendingFinalization": $finalizationJson
            }
            """.trimIndent(),
        )

        assertEquals(emptyFlow.copy(pendingScreenshot = screenshot), flow)
    }

    @Test
    fun `round-trips a calendar flow with its pending Android event`() {
        val flow = normalizePersistedFlow(
            """
            {
              "pendingScreenshot": $screenshotJson,
              "analysis": $calendarAnalysisJson,
              "vocabularySelection": null,
              "pendingFinalization": $finalizationJson
            }
            """.trimIndent(),
        )

        assertEquals(
            PersistedFlow(
                pendingScreenshot = screenshot,
                analysis = calendarAnalysis,
                vocabularySelection = null,
                pendingFinalization = finalization,
            ),
            flow,
        )
    }

    @Test
    fun `round-trips a vocabulary flow with its chosen word`() {
        val flow = normalizePersistedFlow(
            """
            {
              "pendingScreenshot": $screenshotJson,
              "analysis": $vocabularyAnalysisJson,
              "vocabularySelection": $selectionJson,
              "pendingFinalization": null
            }
            """.trimIndent(),
        )

        assertEquals(
            PersistedFlow(
                pendingScreenshot = screenshot,
                analysis = vocabularyAnalysis,
                vocabularySelection = selection,
                pendingFinalization = null,
            ),
            flow,
        )
    }

    private val placeAnalysisJson = """
        {
          "kind": "place",
          "reused": false,
          "analysisId": "analysis-3",
          "expiresAt": "2026-09-05T00:00:00.000Z",
          "draft": {
            "candidates": [
              { "name": "Cafe Lumen", "address": "12 Hang Bac, Hanoi", "note": "Go early" },
              { "name": "Giang Cafe" }
            ],
            "selected": 1
          }
        }
    """.trimIndent()

    /** The chosen place and the edits are inside the draft, so they come back with it. */
    @Test
    fun `round-trips a place flow with its chosen candidate and its edits`() {
        val flow = normalizePersistedFlow(
            """{ "pendingScreenshot": $screenshotJson, "analysis": $placeAnalysisJson, "draftEdited": true }""",
        )

        val analysis = flow.analysis as DraftAnalysis.Place
        assertEquals(1, analysis.draft.selected)
        assertEquals(PlaceCard(name = "Giang Cafe"), analysis.draft.card)
        assertEquals("Go early", analysis.draft.candidates[0].note)
        assertTrue(flow.draftEdited)
        assertEquals(screenshot, flow.pendingScreenshot)
    }

    @Test
    fun `a place flow carries no Android event and no word selection`() {
        val flow = normalizePersistedFlow(
            """
            {
              "analysis": $placeAnalysisJson,
              "vocabularySelection": $selectionJson,
              "pendingFinalization": $finalizationJson
            }
            """.trimIndent(),
        )

        assertTrue(flow.analysis is DraftAnalysis.Place)
        assertNull(flow.vocabularySelection)
        assertNull(flow.pendingFinalization)
    }

    /** A place draft needs a place. One with none is dropped, and the rest of the flow stays. */
    @Test
    fun `drops a place analysis with no candidate, and only that slot`() {
        val empty = placeAnalysisJson.substringBefore("\"draft\"") + "\"draft\": { \"candidates\": [] } }"

        val flow = normalizePersistedFlow("""{ "pendingScreenshot": $screenshotJson, "analysis": $empty }""")

        assertNull(flow.analysis)
        assertEquals(screenshot, flow.pendingScreenshot)
    }

    private val noteAnalysisJson = """
        {
          "kind": "note",
          "reused": false,
          "analysisId": "analysis-9",
          "expiresAt": "2026-09-05T00:00:00.000Z",
          "alternativeKinds": [],
          "draft": {
            "title": "Overnight oats",
            "text": "½ cup oats\n½ cup milk",
            "links": ["https://example.com/overnight-oats", ""]
          }
        }
    """.trimIndent()

    /** The edits are inside the draft, also a link row the user emptied. */
    @Test
    fun `round-trips a note flow with its edits`() {
        val flow = normalizePersistedFlow(
            """{ "pendingScreenshot": $screenshotJson, "analysis": $noteAnalysisJson, "draftEdited": true }""",
        )

        val analysis = flow.analysis as DraftAnalysis.Note
        assertEquals(
            NoteDraft(
                title = "Overnight oats",
                text = "½ cup oats\n½ cup milk",
                links = listOf("https://example.com/overnight-oats", ""),
            ),
            analysis.draft,
        )
        assertTrue(flow.draftEdited)
        assertEquals(screenshot, flow.pendingScreenshot)
    }

    @Test
    fun `a note flow carries no Android event and no word selection`() {
        val flow = normalizePersistedFlow(
            """
            {
              "analysis": $noteAnalysisJson,
              "vocabularySelection": $selectionJson,
              "pendingFinalization": $finalizationJson
            }
            """.trimIndent(),
        )

        assertTrue(flow.analysis is DraftAnalysis.Note)
        assertNull(flow.vocabularySelection)
        assertNull(flow.pendingFinalization)
    }

    /** Invented values. The phone number is not real, and the domain is example.com. */
    @Test
    fun `round-trips a contact flow with its chosen candidate and its edits`() {
        val flow = normalizePersistedFlow(
            """
            {
              "pendingScreenshot": $screenshotJson,
              "analysis": {
                "kind": "contact",
                "analysisId": "analysis-4",
                "expiresAt": "2026-09-05T00:00:00.000Z",
                "draft": {
                  "candidates": [
                    { "name": "Anna Tran", "phones": ["+84 90 555 0101", ""], "emails": ["anna@example.com"] },
                    { "name": "Minh Le", "phones": ["090 555 0102"] }
                  ],
                  "selected": 1
                }
              }
            }
            """.trimIndent(),
        )

        val analysis = flow.analysis as DraftAnalysis.Contact
        assertEquals("Minh Le", analysis.draft.card.name)
        // An emptied row is kept as the screen had it.
        assertEquals(listOf("+84 90 555 0101", ""), analysis.draft.candidates[0].phones)
        assertNull(flow.vocabularySelection)
        assertNull(flow.pendingFinalization)
    }

    @Test
    fun `drops a contact analysis with no candidate`() {
        val flow = normalizePersistedFlow(
            """
            {
              "pendingScreenshot": $screenshotJson,
              "analysis": { "kind": "contact", "analysisId": "a", "expiresAt": "b", "draft": { "candidates": [] } }
            }
            """.trimIndent(),
        )

        assertNull(flow.analysis)
        assertEquals(screenshot, flow.pendingScreenshot)
    }

    @Test
    fun `keeps each kind from carrying the other kind's state`() {
        val calendarWithSelection = normalizePersistedFlow(
            """
            {
              "analysis": $calendarAnalysisJson,
              "vocabularySelection": $selectionJson,
              "pendingFinalization": $finalizationJson
            }
            """.trimIndent(),
        )
        assertNull(calendarWithSelection.vocabularySelection)
        assertEquals(finalization, calendarWithSelection.pendingFinalization)

        val vocabularyWithEvent = normalizePersistedFlow(
            """
            {
              "analysis": $vocabularyAnalysisJson,
              "vocabularySelection": $selectionJson,
              "pendingFinalization": $finalizationJson
            }
            """.trimIndent(),
        )
        assertNull(vocabularyWithEvent.pendingFinalization)
        assertEquals(selection, vocabularyWithEvent.vocabularySelection)
    }

    @Test
    fun `drops a selection whose card is missing its required fields`() {
        val flow = normalizePersistedFlow(
            """
            {
              "analysis": $vocabularyAnalysisJson,
              "vocabularySelection": {
                "selectedTerm": "skepticism",
                "card": { "term": "skepticism" }
              }
            }
            """.trimIndent(),
        )

        assertNull(flow.vocabularySelection)
        assertEquals(vocabularyAnalysis, flow.analysis)
    }

    @Test
    fun `drops a screenshot with an unsupported mime type`() {
        val flow = normalizePersistedFlow(
            """
            { "pendingScreenshot": ${screenshotJson.replace("image/png", "image/gif")} }
            """.trimIndent(),
        )

        assertNull(flow.pendingScreenshot)
    }

    @Test
    fun `drops a screenshot that is missing a field, and only that slot`() {
        val flow = normalizePersistedFlow(
            """
            {
              "pendingScreenshot": { "uri": "file:///cache/a.png", "mimeType": "image/png" },
              "analysis": $calendarAnalysisJson
            }
            """.trimIndent(),
        )

        assertNull(flow.pendingScreenshot)
        assertEquals(calendarAnalysis, flow.analysis)
    }

    @Test
    fun `drops an analysis whose kind is not one Remna knows`() {
        val flow = normalizePersistedFlow(
            """
            { "analysis": ${calendarAnalysisJson.replace("\"calendar\"", "\"recipe\"")} }
            """.trimIndent(),
        )

        assertNull(flow.analysis)
    }

    /** What the store itself does: encode, then read back through the same normalization. */
    @Test
    fun `survives an encode and decode round trip`() {
        val original = PersistedFlow(
            pendingScreenshot = screenshot,
            analysis = calendarAnalysis,
            pendingFinalization = finalization,
        )

        val encoded = FlowJson.encodeToString(PersistedFlow.serializer(), original)

        assertEquals(original, normalizePersistedFlow(encoded))
    }

    // --- the kind switch ------------------------------------------------------------------------

    @Test
    fun `round-trips a flow with a switch on the way and an edited draft`() {
        val original = PersistedFlow(
            pendingScreenshot = screenshot,
            analysis = calendarAnalysis.copy(alternativeKinds = listOf(AnalysisKind.Vocabulary)),
            pendingKindSwitch = AnalysisKind.Vocabulary,
            draftEdited = true,
        )

        val encoded = FlowJson.encodeToString(PersistedFlow.serializer(), original)

        assertEquals(original, normalizePersistedFlow(encoded))
    }

    /** A flow written by an app version from before the switch: none of the new keys are there. */
    @Test
    fun `a flow stored before the kind switch existed still loads`() {
        val flow = normalizePersistedFlow(
            """{ "pendingScreenshot": $screenshotJson, "analysis": $calendarAnalysisJson }""",
        )

        assertEquals(PersistedFlow(pendingScreenshot = screenshot, analysis = calendarAnalysis), flow)
        assertEquals(emptyList<AnalysisKind>(), flow.analysis?.alternativeKinds)
        assertNull(flow.pendingKindSwitch)
        assertFalse(flow.draftEdited)
    }

    /** A draft with an event behind it is locked. It cannot be on its way to another kind as well. */
    @Test
    fun `drops a pending kind switch when an Android event exists`() {
        val flow = normalizePersistedFlow(
            """
            {
              "analysis": $calendarAnalysisJson,
              "pendingFinalization": $finalizationJson,
              "pendingKindSwitch": "vocabulary"
            }
            """.trimIndent(),
        )

        assertNull(flow.pendingKindSwitch)
        assertEquals(finalization, flow.pendingFinalization)
    }

    @Test
    fun `drops a pending kind switch that is not a switch`() {
        // The kind the draft is already on.
        val same = normalizePersistedFlow(
            """{ "analysis": $calendarAnalysisJson, "pendingKindSwitch": "calendar" }""",
        )
        assertNull(same.pendingKindSwitch)

        // A kind this app version does not have.
        val unknown = normalizePersistedFlow(
            """{ "analysis": $calendarAnalysisJson, "pendingKindSwitch": "recipe" }""",
        )
        assertNull(unknown.pendingKindSwitch)
        assertEquals(calendarAnalysis, unknown.analysis)

        // No draft to switch.
        val noDraft = normalizePersistedFlow(
            """{ "pendingScreenshot": $screenshotJson, "pendingKindSwitch": "vocabulary", "draftEdited": true }""",
        )
        assertNull(noDraft.pendingKindSwitch)
        assertFalse(noDraft.draftEdited)
    }

    @Test
    fun `reads the kinds a stored draft can switch to`() {
        val analysisJson = calendarAnalysisJson.replace(
            "\"reused\": false,",
            "\"reused\": false, \"alternativeKinds\": [\"vocabulary\"],",
        )

        val flow = normalizePersistedFlow("""{ "pendingScreenshot": $screenshotJson, "analysis": $analysisJson }""")

        assertEquals(listOf(AnalysisKind.Vocabulary), flow.analysis?.alternativeKinds)
        assertEquals(screenshot, flow.pendingScreenshot)
    }

    // --- the onboarding sample ------------------------------------------------------------------

    @Test
    fun `keeps the sample kind of a flow with a screenshot`() {
        val event = normalizePersistedFlow("""{ "pendingScreenshot": $screenshotJson, "sample": "event" }""")
        val word = normalizePersistedFlow("""{ "pendingScreenshot": $screenshotJson, "sample": "word" }""")

        assertEquals(PersistedFlow(pendingScreenshot = screenshot, sample = SampleKind.Event), event)
        assertEquals(PersistedFlow(pendingScreenshot = screenshot, sample = SampleKind.Word), word)
        assertTrue(event.isSample)
    }

    /** The sample describes a screenshot. With the screenshot slot dropped, there is nothing to describe. */
    @Test
    fun `drops the sample kind when there is no screenshot`() {
        assertEquals(emptyFlow, normalizePersistedFlow("""{ "sample": "event" }"""))
    }

    @Test
    fun `a flow without the sample kind, or with a value it does not know, is not a sample`() {
        assertEquals(
            PersistedFlow(pendingScreenshot = screenshot),
            normalizePersistedFlow("""{ "pendingScreenshot": $screenshotJson }"""),
        )
        assertEquals(
            PersistedFlow(pendingScreenshot = screenshot),
            normalizePersistedFlow("""{ "pendingScreenshot": $screenshotJson, "sample": "place" }"""),
        )
        assertEquals(
            PersistedFlow(pendingScreenshot = screenshot),
            normalizePersistedFlow("""{ "pendingScreenshot": $screenshotJson, "sample": true }"""),
        )
    }

    /** `isSample` is computed from the kind. It must not be written as a field of its own. */
    @Test
    fun `the sample kind survives an encode and decode round trip`() {
        val original = PersistedFlow(pendingScreenshot = screenshot, sample = SampleKind.Word)

        val encoded = FlowJson.encodeToString(PersistedFlow.serializer(), original)

        assertFalse(encoded.contains("isSample"))
        assertEquals(original, normalizePersistedFlow(encoded))
    }
}
