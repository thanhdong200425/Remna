@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.domain.handoff

import com.dong.remna.core.testing.SavedItemFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.time.ExperimentalTime

class HandOffTest {

    /** The id is the one Android gave the event when Remnas created it. */
    @Test
    fun `an event opens its Android event id`() {
        val event = SavedItemFixtures.event("e1")

        assertEquals(HandOff.CalendarEvent(eventId = "event-e1"), event.handOff())
    }

    /** What a person would type in the search field of a map app. */
    @Test
    fun `a place searches for its name and its address`() {
        val place = SavedItemFixtures.place("p1", name = "Cafe Lumen", address = "12 Hang Bac, Hanoi")

        assertEquals(HandOff.MapSearch(query = "Cafe Lumen, 12 Hang Bac, Hanoi"), place.handOff())
    }

    @Test
    fun `a place with only an address, or only a name, searches for that`() {
        assertEquals(
            HandOff.MapSearch(query = "27 Nguyen Trai Street"),
            SavedItemFixtures.place("p1", name = null, address = "27 Nguyen Trai Street").handOff(),
        )
        assertEquals(
            HandOff.MapSearch(query = "Paper Lantern"),
            SavedItemFixtures.place("p2", name = "Paper Lantern", address = null).handOff(),
        )
    }

    /** A `+` for a space is the form of a web form. Some map apps would search for a plus sign. */
    @Test
    fun `the geo link percent-encodes the query, with %20 for a space`() {
        assertEquals("geo:0,0?q=Cafe%20Lumen%2C%2012%20Hang%20Bac", geoUri("Cafe Lumen, 12 Hang Bac"))
        // A name in another script, and the signs that have a meaning in a link.
        assertEquals("geo:0,0?q=Ph%E1%BB%9F%20%26%20B%C3%BAn%3F%23", geoUri("Phở & Bún?#"))
    }

    @Test
    fun `the web link is a Google Maps search for the same query`() {
        assertEquals(
            "https://www.google.com/maps/search/?api=1&query=Cafe%20Lumen%2C%2012%20Hang%20Bac",
            mapsWebUrl("Cafe Lumen, 12 Hang Bac"),
        )
    }

    /** Invented values. The phone numbers are not real, and the domain is example.com. */
    @Test
    fun `a contact fills the form with every field`() {
        val contact = SavedItemFixtures.contact(
            "c1",
            name = "Anna Tran",
            company = "Northwind Studio",
            jobTitle = "Product designer",
            phones = listOf("+84 90 555 0101", "+84 24 555 0102"),
            emails = listOf("anna@example.com"),
        )

        assertEquals(
            HandOff.NewContact(
                name = "Anna Tran",
                company = "Northwind Studio",
                jobTitle = "Product designer",
                phones = listOf("+84 90 555 0101", "+84 24 555 0102"),
                emails = listOf("anna@example.com"),
            ),
            contact.handOff(),
        )
    }

    /** A word goes to AnkiDroid with its own code, which needs a deck and a permission. */
    @Test
    fun `a word has no hand-off`() {
        assertNull(SavedItemFixtures.word("w1").handOff())
    }

    /** "Open in calendar" exists only after "Add to calendar" wrote an event. */
    @Test
    fun `a task or a reminder opens its calendar event once it has one`() {
        assertNull(SavedItemFixtures.task("t1").handOff())
        assertNull(SavedItemFixtures.reminder("r1").handOff())
        assertEquals(
            HandOff.CalendarEvent(eventId = "4021"),
            SavedItemFixtures.task("t1", calendarEventId = "4021").handOff(),
        )
        assertEquals(
            HandOff.CalendarEvent(eventId = "4022"),
            SavedItemFixtures.reminder("r1", calendarEventId = "4022").handOff(),
        )
    }

    @Test
    fun `the share text is the title, the line that says when, and the note, one per line`() {
        assertEquals(
            HandOff.ShareText("Send the report\nDue: Sep 11, 2026\nAsk Lan first"),
            shareText("Send the report", "Due: Sep 11, 2026", "Ask Lan first"),
        )
        assertEquals(HandOff.ShareText("Buy milk"), shareText("Buy milk", whenLine = null, note = null))
    }
}
