@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.data.library

import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.testing.SavedItemFixtures
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

class SavedItemMapperTest {

    private val mapper = SavedItemMapper(BASE_URL, SavedItemFixtures.JSON)

    @Test
    fun `maps every field of a calendar item`() {
        val item = mapper.toDomain(
            SavedItemFixtures.eventDto(id = "item-1", title = "Team planning").copy(
                location = "Room 2",
                notes = "Bring the deck",
            ),
        )

        assertEquals("item-1", item.id)
        assertEquals("Team planning", item.title)
        assertEquals(Instant.parse("2026-09-08T02:00:00.000Z"), item.startAt)
        assertEquals(Instant.parse("2026-09-08T03:00:00.000Z"), item.endAt)
        assertEquals(TimeZone.of("Asia/Ho_Chi_Minh"), item.timeZone)
        assertEquals("Room 2", item.location)
        assertEquals("Bring the deck", item.notes)
        assertEquals(30, item.reminderMinutesBeforeStart)
        assertEquals("event-item-1", item.androidEventId)
    }

    @Test
    fun `maps every field of a vocabulary item`() {
        val item = mapper.toDomain(
            SavedItemFixtures.wordDto(id = "word-1", term = "ubiquitous").copy(
                partOfSpeech = "adjective",
                pronunciation = "/juːˈbɪkwɪtəs/",
                example = "Screens are ubiquitous.",
                sourceSentence = "Screens are ubiquitous now.",
            ),
        )

        assertEquals("word-1", item.id)
        assertEquals("ubiquitous", item.term)
        assertEquals("A definition.", item.definition)
        assertEquals("adjective", item.partOfSpeech)
        assertEquals("Screens are ubiquitous.", item.example)
        assertEquals("Screens are ubiquitous now.", item.sourceSentence)
    }

    /** A list row has no `screenshot` key at all, because list reads issue no token. */
    @Test
    fun `a missing screenshot is null`() {
        assertNull(mapper.toDomain(SavedItemFixtures.eventDto("item-1")).screenshot)
        assertNull(mapper.toDomain(SavedItemFixtures.wordDto("word-1")).screenshot)
    }

    /**
     * The server sends a path rooted at `/api`, and the base URL already ends in `/api/`. Joining
     * them without stripping the suffix would ask for `/api/api/...` and answer 404.
     */
    @Test
    fun `the relative screenshot path becomes an absolute url`() {
        val access = ScreenshotAccessDto(
            url = "/api/items/item-1/screenshot",
            accessToken = "token-1",
        )

        val item = mapper.toDomain(SavedItemFixtures.eventDto("item-1", screenshot = access))

        assertEquals("http://192.168.1.5:3001/api/items/item-1/screenshot", item.screenshot?.url)
        assertEquals("token-1", item.screenshot?.accessToken)
    }

    /** The generated base URL has a trailing slash; a build that ever drops it must still work. */
    @Test
    fun `the base url works with or without its trailing slash`() {
        val access = ScreenshotAccessDto(url = "/api/x/screenshot", accessToken = "t")
        val dto = SavedItemFixtures.eventDto("item-1", screenshot = access)

        assertEquals(
            SavedItemMapper("http://host:3001/api", SavedItemFixtures.JSON).toDomain(dto).screenshot?.url,
            SavedItemMapper("http://host:3001/api/", SavedItemFixtures.JSON).toDomain(dto).screenshot?.url,
        )
    }

    // Envelopes: what `GET /items` and `GET /items/{id}` answer.

    /**
     * Decoded from the literal JSON the backend sends, extra keys included. `outcome` and `reused`
     * are not modeled, so this also proves the app's [kotlinx.serialization.json.Json] ignores them.
     */
    @Test
    fun `decodes a calendar envelope`() {
        val envelope = SavedItemFixtures.JSON.decodeFromString(
            SavedItemEnvelopeDto.serializer(),
            """
            {"outcome":"existing_item","kind":"calendar","reused":true,
             "item":{"id":"item-1","title":"Team planning",
                     "startAt":"2026-09-08T02:00:00.000Z","endAt":"2026-09-08T03:00:00.000Z",
                     "timeZone":"Asia/Ho_Chi_Minh","location":null,"notes":null,
                     "reminderMinutesBeforeStart":30,"androidCalendarId":"1",
                     "androidEventId":"event-item-1","createdAt":"2026-09-04T00:00:00.000Z"}}
            """.trimIndent(),
        )

        val item = mapper.toDomain(envelope) as SavedItem.Event

        assertEquals("item-1", item.id)
        assertEquals("Team planning", item.title)
        assertEquals("event-item-1", item.androidEventId)
        assertNull(item.screenshot)
    }

    @Test
    fun `decodes a vocabulary envelope`() {
        val envelope = SavedItemFixtures.envelope(SavedItemFixtures.wordDto("word-1", term = "ubiquitous"))

        val item = mapper.toDomain(envelope) as SavedItem.Word

        assertEquals("word-1", item.id)
        assertEquals("ubiquitous", item.term)
    }

    /** The body the backend sends for a place, with keys this app does not model. */
    @Test
    fun `decodes a place envelope`() {
        val envelope = SavedItemFixtures.JSON.decodeFromString(
            SavedItemEnvelopeDto.serializer(),
            """
            {"outcome":"existing_item","kind":"place","reused":true,
             "item":{"id":"place-1","name":"Cafe Lumen","address":"12 Hang Bac, Hanoi","note":null,
                     "createdAt":"2026-09-05T00:00:00.000Z"}}
            """.trimIndent(),
        )

        val item = mapper.toDomain(envelope) as SavedItem.Place

        assertEquals("place-1", item.id)
        assertEquals("Cafe Lumen", item.name)
        assertEquals("12 Hang Bac, Hanoi", item.address)
        assertNull(item.note)
        assertEquals(Instant.parse("2026-09-05T00:00:00.000Z"), item.createdAt)
        assertNull(item.screenshot)
    }

    /** "Meet me at 12 Hang Bac": a place can have no name. */
    @Test
    fun `a place with no name keeps its address`() {
        val item = mapper.toDomain(SavedItemFixtures.placeDto("place-2", name = null))

        assertNull(item.name)
        assertEquals("12 Hang Bac, Hanoi", item.address)
    }

    /** The body the backend sends for a note. The line break of the text stays. */
    @Test
    fun `decodes a note envelope`() {
        val envelope = SavedItemFixtures.JSON.decodeFromString(
            SavedItemEnvelopeDto.serializer(),
            """
            {"outcome":"existing_item","kind":"note","reused":true,
             "item":{"id":"note-1","title":"Overnight oats","text":"½ cup oats\n½ cup milk",
                     "links":["https://example.com/overnight-oats"],
                     "createdAt":"2026-09-08T00:00:00.000Z"}}
            """.trimIndent(),
        )

        val item = mapper.toDomain(envelope) as SavedItem.Note

        assertEquals("note-1", item.id)
        assertEquals("Overnight oats", item.title)
        assertEquals("½ cup oats\n½ cup milk", item.text)
        assertEquals(listOf("https://example.com/overnight-oats"), item.links)
        assertEquals(Instant.parse("2026-09-08T00:00:00.000Z"), item.createdAt)
        assertNull(item.screenshot)
    }

    /** A note needs a text or a link. The title, and one of the two, can be missing. */
    @Test
    fun `a note with no title and no link keeps its text`() {
        val envelope = SavedItemFixtures.JSON.decodeFromString(
            SavedItemEnvelopeDto.serializer(),
            """
            {"kind":"note","item":{"id":"note-2","title":null,"text":"Wi-Fi: lumen2026","links":[],
                                   "createdAt":"2026-09-08T00:00:00.000Z"}}
            """.trimIndent(),
        )

        val item = mapper.toDomain(envelope) as SavedItem.Note

        assertNull(item.title)
        assertEquals("Wi-Fi: lumen2026", item.text)
        assertEquals(emptyList<String>(), item.links)
    }

    /** Invented values. The phone numbers are not real, and the domain is example.com. */
    @Test
    fun `decodes a contact envelope`() {
        val envelope = SavedItemFixtures.JSON.decodeFromString(
            SavedItemEnvelopeDto.serializer(),
            """
            {"outcome":"existing_item","kind":"contact","reused":true,
             "item":{"id":"contact-1","name":"Anna Tran","company":"Northwind Studio","jobTitle":null,
                     "phones":["+84 90 555 0101","+84 24 555 0102"],"emails":["anna@example.com"],
                     "createdAt":"2026-09-06T00:00:00.000Z"}}
            """.trimIndent(),
        )

        val item = mapper.toDomain(envelope) as SavedItem.Contact

        assertEquals("contact-1", item.id)
        assertEquals("Anna Tran", item.name)
        assertEquals("Northwind Studio", item.company)
        assertNull(item.jobTitle)
        assertEquals(listOf("+84 90 555 0101", "+84 24 555 0102"), item.phones)
        assertEquals(listOf("anna@example.com"), item.emails)
    }

    /** The body `task.handler.ts` builds. `calendarEventId` is `Item.externalId` on the server. */
    @Test
    fun `decodes a task envelope with its due date, zone and calendar event`() {
        val envelope = SavedItemFixtures.JSON.decodeFromString(
            SavedItemEnvelopeDto.serializer(),
            """
            {"outcome":"existing_item","kind":"task","reused":true,
             "item":{"id":"task-1","title":"Send the report","dueDate":"2026-10-16","dueTime":"17:00",
                     "timeZone":"Asia/Ho_Chi_Minh","note":null,"calendarEventId":"4021",
                     "createdAt":"2026-10-12T02:00:00.000Z"}}
            """.trimIndent(),
        )

        val item = mapper.toDomain(envelope) as SavedItem.Task

        assertEquals("Send the report", item.title)
        assertEquals(LocalDate(2026, 10, 16), item.dueDate)
        assertEquals(LocalTime(17, 0), item.dueTime)
        assertEquals(TimeZone.of("Asia/Ho_Chi_Minh"), item.timeZone)
        assertEquals("4021", item.calendarEventId)
    }

    @Test
    fun `a task with no due date and no calendar event decodes`() {
        val envelope = SavedItemFixtures.JSON.decodeFromString(
            SavedItemEnvelopeDto.serializer(),
            """
            {"kind":"task",
             "item":{"id":"task-2","title":"Buy milk","dueDate":null,"dueTime":null,
                     "timeZone":"Asia/Ho_Chi_Minh","note":"Two bottles","calendarEventId":null,
                     "createdAt":"2026-10-12T02:00:00.000Z"}}
            """.trimIndent(),
        )

        val item = mapper.toDomain(envelope) as SavedItem.Task

        assertNull(item.dueDate)
        assertNull(item.dueTime)
        assertNull(item.calendarEventId)
        assertEquals("Two bottles", item.note)
    }

    @Test
    fun `decodes a reminder envelope`() {
        val envelope = SavedItemFixtures.JSON.decodeFromString(
            SavedItemEnvelopeDto.serializer(),
            """
            {"kind":"reminder",
             "item":{"id":"reminder-1","title":"Call mom","date":"2026-10-12","time":"18:00",
                     "timeZone":"Asia/Ho_Chi_Minh","note":null,"calendarEventId":null,
                     "createdAt":"2026-10-12T02:00:00.000Z"}}
            """.trimIndent(),
        )

        val item = mapper.toDomain(envelope) as SavedItem.Reminder

        assertEquals("Call mom", item.title)
        assertEquals(LocalDate(2026, 10, 12), item.date)
        assertEquals(LocalTime(18, 0), item.time)
        assertNull(item.calendarEventId)
    }

    /** `ankiNoteId` is `Item.externalId` on the server: the note that holds the word in AnkiDroid. */
    @Test
    fun `a word carries its Anki note id`() {
        val envelope = SavedItemFixtures.JSON.decodeFromString(
            SavedItemEnvelopeDto.serializer(),
            """
            {"outcome":"existing_item","kind":"vocabulary","reused":true,
             "item":{"id":"word-1","term":"ubiquitous","definition":"Present everywhere at once.",
                     "partOfSpeech":"adjective","pronunciation":null,"example":null,
                     "sourceSentence":null,"ankiNoteId":"1728610000000",
                     "createdAt":"2026-09-03T00:00:00.000Z"}}
            """.trimIndent(),
        )

        assertEquals("1728610000000", (mapper.toDomain(envelope) as SavedItem.Word).ankiNoteId)
    }

    /** A word that is not in Anki sends null. A backend from before step 2 sends no key at all. */
    @Test
    fun `a word with a null or a missing ankiNoteId is not in Anki`() {
        fun word(noteKey: String) = SavedItemFixtures.JSON.decodeFromString(
            SavedItemEnvelopeDto.serializer(),
            """
            {"kind":"vocabulary",
             "item":{"id":"word-1","term":"ubiquitous","definition":"Present everywhere at once.",
                     $noteKey"createdAt":"2026-09-03T00:00:00.000Z"}}
            """.trimIndent(),
        ).let { mapper.toDomain(it) as SavedItem.Word }

        assertNull(word(noteKey = """"ankiNoteId":null,""").ankiNoteId)
        assertNull(word(noteKey = "").ankiNoteId)
    }

    /** A backend that has gained a kind must not break the library of an app that predates it. */
    @Test
    fun `an unknown kind is null, not a failure`() {
        val envelope = SavedItemFixtures.envelope(SavedItemFixtures.wordDto("x")).copy(kind = "recipe")

        assertNull(mapper.toDomain(envelope))
    }

    /** A known kind is a promise about the body, so a body that breaks it is not skipped. */
    @Test
    fun `a known kind with the wrong body throws`() {
        val envelope = SavedItemFixtures.envelope(SavedItemFixtures.wordDto("w1")).copy(kind = "calendar")

        assertThrows(SerializationException::class.java) { mapper.toDomain(envelope) }
    }

    private companion object {
        const val BASE_URL = "http://192.168.1.5:3001/api/"
    }
}
