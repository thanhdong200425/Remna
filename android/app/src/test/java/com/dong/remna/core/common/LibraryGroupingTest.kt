@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.common

import com.dong.remna.core.testing.SavedItemFixtures.event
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
}
