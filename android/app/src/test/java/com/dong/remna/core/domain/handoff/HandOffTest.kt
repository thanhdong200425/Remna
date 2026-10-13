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

    @Test
    fun `a note shares its title, its text and its links, with an empty line between them`() {
        val note = SavedItemFixtures.note(
            "n1",
            title = "Overnight oats",
            text = "½ cup oats\n½ cup milk",
            links = listOf("https://example.com/overnight-oats", "https://example.org/chia"),
        )

        assertEquals(
            HandOff.ShareText(
                "Overnight oats\n\n½ cup oats\n½ cup milk\n\nhttps://example.com/overnight-oats\nhttps://example.org/chia",
            ),
            note.handOff(),
        )
    }

    /** The text of a screenshot often shows the link. The notes app must not get it twice. */
    @Test
    fun `a link that the text of a note shows is not written a second time`() {
        assertEquals(
            HandOff.ShareText("See example.com/overnight-oats for the steps.\n\nhttps://example.org/chia"),
            noteShareText(
                title = null,
                text = "See example.com/overnight-oats for the steps.",
                links = listOf("https://example.com/overnight-oats", "https://example.org/chia"),
            ),
        )
    }

    /** `example.com` is not on the screen because `example.com/menu` is. Both links are kept. */
    @Test
    fun `a link is shown by the text only as a whole word`() {
        assertEquals(
            HandOff.ShareText("Menu: example.com/menu\n\nhttps://example.com"),
            noteShareText(
                title = null,
                text = "Menu: example.com/menu",
                links = listOf("https://example.com/menu", "https://example.com"),
            ),
        )
    }

    @Test
    fun `a note with only a link, or only a text, shares that`() {
        assertEquals(
            HandOff.ShareText("https://example.com/a"),
            noteShareText(title = null, text = null, links = listOf("https://example.com/a")),
        )
        assertEquals(
            HandOff.ShareText("Wi-Fi: lumen2026"),
            noteShareText(title = " ", text = "Wi-Fi: lumen2026", links = emptyList()),
        )
    }

    @Test
    fun `a web link of a note opens with its scheme`() {
        assertEquals(HandOff.OpenLink("https://example.com/a"), openLinkOf("https://example.com/a"))
        assertEquals(HandOff.OpenLink("https://example.com/a"), openLinkOf("example.com/a"))
    }

    /**
     * The server stores only web links. The app checks again, so a wrong value in the database can
     * never start another app.
     */
    @Test
    fun `a value that is not a web link opens nothing`() {
        assertNull(openLinkOf("javascript:alert(1)"))
        assertNull(openLinkOf("intent://scan/#Intent;scheme=zxing;end"))
        assertNull(openLinkOf("file:///sdcard/a.html"))
        assertNull(openLinkOf("https://google.com@evil.example/login"))
    }
}
