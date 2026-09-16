@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.data.library

import com.dong.remna.core.testing.SavedItemFixtures
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

class SavedItemMapperTest {

    private val mapper = SavedItemMapper(BASE_URL)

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
            url = "/api/calendar-items/item-1/screenshot",
            accessToken = "token-1",
        )

        val item = mapper.toDomain(SavedItemFixtures.eventDto("item-1", screenshot = access))

        assertEquals("http://192.168.1.5:3001/api/calendar-items/item-1/screenshot", item.screenshot?.url)
        assertEquals("token-1", item.screenshot?.accessToken)
    }

    /** The generated base URL has a trailing slash; a build that ever drops it must still work. */
    @Test
    fun `the base url works with or without its trailing slash`() {
        val access = ScreenshotAccessDto(url = "/api/x/screenshot", accessToken = "t")
        val dto = SavedItemFixtures.eventDto("item-1", screenshot = access)

        assertEquals(
            SavedItemMapper("http://host:3001/api").toDomain(dto).screenshot?.url,
            SavedItemMapper("http://host:3001/api/").toDomain(dto).screenshot?.url,
        )
    }

    private companion object {
        const val BASE_URL = "http://192.168.1.5:3001/api/"
    }
}
