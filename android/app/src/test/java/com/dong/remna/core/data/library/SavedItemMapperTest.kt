@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.data.library

import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.testing.SavedItemFixtures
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
