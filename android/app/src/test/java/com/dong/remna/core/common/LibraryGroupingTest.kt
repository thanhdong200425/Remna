@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.common

import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.testing.SavedItemFixtures.contact
import com.dong.remna.core.testing.SavedItemFixtures.event
import com.dong.remna.core.testing.SavedItemFixtures.note
import com.dong.remna.core.testing.SavedItemFixtures.place
import com.dong.remna.core.testing.SavedItemFixtures.word
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * Port of `expo/src/lib/__tests__/library-grouping-test.ts`, case for case.
 *
 * The one case that does not come over is "treats an unparsable timestamp as earlier". It cannot
 * happen here: `createdAt` is an `Instant` by the time it leaves `SavedItemMapper`, and a body the
 * mapper cannot parse fails the whole read rather than producing an item with a broken date.
 */
class LibraryGroupingTest {

    private val now = Instant.parse("2026-09-05T00:00:00.000Z")

    private val items = listOf(
        event("1", title = "Dentist", createdAt = "2026-09-04T00:00:00.000Z", location = "Smile Dental"),
        word("2", term = "ubiquitous", createdAt = "2026-09-03T00:00:00.000Z"),
    )

    @Test
    fun `keeps everything when the filter is all and the query is blank`() {
        assertEquals(2, filterSavedItems(items, LibraryFilter.All, "  ").size)
    }

    @Test
    fun `filters by kind`() {
        assertEquals(listOf(items[0]), filterSavedItems(items, LibraryFilter.Calendar, ""))
        assertEquals(listOf(items[1]), filterSavedItems(items, LibraryFilter.Vocabulary, ""))
    }

    /** "SMILE" finds the event by its location, "everywhere" finds the word by its definition. */
    @Test
    fun `searches case-insensitively across secondary fields`() {
        assertEquals(listOf(items[0]), filterSavedItems(items, LibraryFilter.All, "SMILE"))
        assertEquals(listOf(items[1]), filterSavedItems(items, LibraryFilter.All, "everywhere"))
    }

    @Test
    fun `filters places, and searches a place by name, address and note`() {
        val lumen = place("3", name = "Cafe Lumen", address = "12 Hang Bac, Hanoi", note = "Egg coffee")
        val all = items + lumen

        assertEquals(listOf(lumen), filterSavedItems(all, LibraryFilter.Place, ""))
        assertEquals(listOf(lumen), filterSavedItems(all, LibraryFilter.All, "lumen"))
        assertEquals(listOf(lumen), filterSavedItems(all, LibraryFilter.All, "HANG BAC"))
        assertEquals(listOf(lumen), filterSavedItems(all, LibraryFilter.All, "egg"))
        assertEquals(emptyList<Any>(), filterSavedItems(all, LibraryFilter.Calendar, "lumen"))
    }

    /** A person often remembers a word of the text or the name of the website. */
    @Test
    fun `filters notes, and searches a note by title, text and link`() {
        val oats = note(
            "9",
            title = "Overnight oats",
            text = "½ cup rolled oats\nMix, then chill.",
            links = listOf("https://example.com/breakfast"),
        )
        val all = items + oats

        assertEquals(listOf(oats), filterSavedItems(all, LibraryFilter.Note, ""))
        assertEquals(listOf(oats), filterSavedItems(all, LibraryFilter.All, "overnight"))
        assertEquals(listOf(oats), filterSavedItems(all, LibraryFilter.All, "CHILL"))
        assertEquals(listOf(oats), filterSavedItems(all, LibraryFilter.All, "example.com"))
        assertEquals(emptyList<Any>(), filterSavedItems(all, LibraryFilter.Place, "oats"))
    }

    /** A phone number is how a person often remembers a contact, so it is searchable. */
    @Test
    fun `filters contacts, and searches a contact by name, company, phone and email`() {
        val anna = contact(
            "4",
            name = "Anna Tran",
            company = "Northwind Studio",
            jobTitle = "Product designer",
            phones = listOf("+84 90 555 0101"),
            emails = listOf("anna@example.com"),
        )
        val all = items + anna

        assertEquals(listOf(anna), filterSavedItems(all, LibraryFilter.Contact, ""))
        assertEquals(listOf(anna), filterSavedItems(all, LibraryFilter.All, "anna tran"))
        assertEquals(listOf(anna), filterSavedItems(all, LibraryFilter.All, "northwind"))
        assertEquals(listOf(anna), filterSavedItems(all, LibraryFilter.All, "designer"))
        assertEquals(listOf(anna), filterSavedItems(all, LibraryFilter.All, "555 0101"))
        assertEquals(listOf(anna), filterSavedItems(all, LibraryFilter.All, "ANNA@EXAMPLE"))
    }

    @Test
    fun `applies kind and query together`() {
        assertEquals(emptyList<Any>(), filterSavedItems(items, LibraryFilter.Vocabulary, "dentist"))
    }

    /** An event's date is deliberately not searchable — the text on screen is locale-formatted. */
    @Test
    fun `does not search the date`() {
        assertEquals(emptyList<Any>(), filterSavedItems(items, LibraryFilter.All, "september"))
    }

    @Test
    fun `splits on the seven-day boundary`() {
        val groups = groupSavedItems(
            listOf(
                event("1", title = "Recent", createdAt = "2026-09-04T00:00:00.000Z"),
                event("2", title = "Old", createdAt = "2026-08-01T00:00:00.000Z"),
            ),
            now,
        )

        assertEquals(
            listOf(LibraryGroupLabel.ThisWeek, LibraryGroupLabel.Earlier),
            groups.map { it.label },
        )
        assertEquals(1, groups[0].items.size)
        assertEquals(1, groups[1].items.size)
    }

    /** Exactly seven days old is still this week: the cutoff is inclusive, as Expo's `>=` is. */
    @Test
    fun `the cutoff itself counts as this week`() {
        val groups = groupSavedItems(
            listOf(event("1", createdAt = "2026-08-29T00:00:00.000Z")),
            now,
        )

        assertEquals(listOf(LibraryGroupLabel.ThisWeek), groups.map { it.label })
    }

    /** The list must never render a heading with no rows under it. */
    @Test
    fun `drops an empty bucket`() {
        val groups = groupSavedItems(
            listOf(event("1", title = "Recent", createdAt = "2026-09-04T00:00:00.000Z")),
            now,
        )

        assertEquals(1, groups.size)
        assertEquals(LibraryGroupLabel.ThisWeek, groups[0].label)
    }

    @Test
    fun `nothing saved is no groups at all`() {
        assertEquals(emptyList<LibraryGroup>(), groupSavedItems(emptyList(), now))
    }

    /** Home prints these numbers on its Library tiles. A kind with no item has no entry. */
    @Test
    fun `counts the saved items of each kind`() {
        val counts = countByKind(items + word("3") + place("4") + note("5"))

        assertEquals(
            mapOf(
                AnalysisKind.Calendar to 1,
                AnalysisKind.Vocabulary to 2,
                AnalysisKind.Place to 1,
                AnalysisKind.Note to 1,
            ),
            counts,
        )
        assertEquals(emptyMap<AnalysisKind, Int>(), countByKind(emptyList()))
    }

    /** Every kind has its own filter, and All has none. A tile of Home takes its colours from this. */
    @Test
    fun `a filter names its kind, and All names none`() {
        assertEquals(null, LibraryFilter.All.kind)
        assertEquals(
            AnalysisKind.entries.toSet(),
            LibraryFilter.entries.mapNotNull { it.kind }.toSet(),
        )
        assertEquals(AnalysisKind.entries.size, LibraryFilter.entries.size - 1)
    }
}
