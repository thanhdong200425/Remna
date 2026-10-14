@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.common

import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.testing.SavedItemFixtures.contact
import com.dong.remna.core.testing.SavedItemFixtures.event
import com.dong.remna.core.testing.SavedItemFixtures.note
import com.dong.remna.core.testing.SavedItemFixtures.place
import com.dong.remna.core.testing.SavedItemFixtures.reminder
import com.dong.remna.core.testing.SavedItemFixtures.task
import com.dong.remna.core.testing.SavedItemFixtures.word
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * The rows of Home's "Up next".
 *
 * The fixtures are in Asia/Ho_Chi_Minh, which is UTC+7 all year. [now] is 10:00 there on
 * 2026-09-08.
 */
class UpcomingItemsTest {

    private val now = Instant.parse("2026-09-08T03:00:00.000Z")
    private val newYork = TimeZone.of("America/New_York")

    private fun upNext(vararg items: SavedItem) = upcomingItems(items.toList(), now, limit = 3)

    @Test
    fun `an event that starts later is up next, with its day and time in its own zone`() {
        val dinner = event("1", startAt = "2026-09-08T12:00:00.000Z")

        assertEquals(
            listOf(UpcomingItem(dinner, LocalDate(2026, 9, 8), LocalTime(19, 0), UpcomingDay.Today)),
            upNext(dinner),
        )
    }

    /** "Up next" is what is still to come. An event that is running is not next any more. */
    @Test
    fun `an event that has started is not up next`() {
        assertEquals(emptyList<UpcomingItem>(), upNext(event("1", startAt = "2026-09-08T02:59:00.000Z")))
    }

    @Test
    fun `an event that starts at this moment is still up next`() {
        assertEquals(listOf("1"), upNext(event("1", startAt = "2026-09-08T03:00:00.000Z")).map { it.item.id })
    }

    @Test
    fun `a reminder counts at its time in its own zone`() {
        val later = reminder("1", date = LocalDate(2026, 9, 8), time = LocalTime(18, 0))
        val passed = reminder("2", date = LocalDate(2026, 9, 8), time = LocalTime(9, 59))

        assertEquals(
            listOf(UpcomingItem(later, LocalDate(2026, 9, 8), LocalTime(18, 0), UpcomingDay.Today)),
            upNext(passed, later),
        )
    }

    @Test
    fun `a task with a due time counts at that time`() {
        val later = task("1", dueDate = LocalDate(2026, 9, 8), dueTime = LocalTime(17, 0))
        val passed = task("2", dueDate = LocalDate(2026, 9, 8), dueTime = LocalTime(9, 0))

        assertEquals(listOf("1"), upNext(passed, later).map { it.item.id })
    }

    /** No time, so the task is due until the day ends. It has no time to show. */
    @Test
    fun `a task with only a due date counts for that whole day`() {
        val today = task("1", dueDate = LocalDate(2026, 9, 8), dueTime = null)
        val yesterday = task("2", dueDate = LocalDate(2026, 9, 7), dueTime = null)

        assertEquals(
            listOf(UpcomingItem(today, LocalDate(2026, 9, 8), null, UpcomingDay.Today)),
            upNext(yesterday, today),
        )
    }

    @Test
    fun `an item with no time is never up next`() {
        assertEquals(
            emptyList<UpcomingItem>(),
            upNext(task("1", dueDate = null, dueTime = null), word("2"), place("3"), contact("4"), note("5")),
        )
    }

    /** The library gives the newest first. "Up next" has its own order. */
    @Test
    fun `the soonest comes first, whatever the order of saving`() {
        val friday = event("1", startAt = "2026-09-11T02:00:00.000Z")
        val tonight = reminder("2", date = LocalDate(2026, 9, 8), time = LocalTime(20, 0))
        val tomorrow = task("3", dueDate = LocalDate(2026, 9, 9), dueTime = LocalTime(8, 0))

        assertEquals(listOf("2", "3", "1"), upNext(friday, tonight, tomorrow).map { it.item.id })
    }

    @Test
    fun `a task with only a due date sorts at the start of its day`() {
        val morning = event("1", startAt = "2026-09-09T01:00:00.000Z")
        val thatDay = task("2", dueDate = LocalDate(2026, 9, 9), dueTime = null)

        assertEquals(listOf("2", "1"), upNext(morning, thatDay).map { it.item.id })
    }

    @Test
    fun `two items at the same moment keep the order of the library`() {
        val first = event("1", startAt = "2026-09-09T01:00:00.000Z")
        val second = reminder("2", date = LocalDate(2026, 9, 9), time = LocalTime(8, 0))

        assertEquals(listOf("1", "2"), upNext(first, second).map { it.item.id })
        assertEquals(listOf("2", "1"), upNext(second, first).map { it.item.id })
    }

    @Test
    fun `the list stops at the limit`() {
        // Five days in a row from 2026-09-10, given the newest first like the library.
        val events = (1..5).map { event("$it", startAt = "2026-09-${it + 9}T12:00:00.000Z") }.reversed()

        assertEquals(listOf("1", "2", "3"), upcomingItems(events, now, limit = 3).map { it.item.id })
    }

    @Test
    fun `the day is today, tomorrow or later`() {
        val today = event("1", startAt = "2026-09-08T16:59:00.000Z")
        val tomorrow = event("2", startAt = "2026-09-08T17:00:00.000Z")
        val later = event("3", startAt = "2026-09-09T17:00:00.000Z")

        assertEquals(
            listOf(UpcomingDay.Today, UpcomingDay.Tomorrow, UpcomingDay.Later),
            upNext(today, tomorrow, later).map { it.day },
        )
    }

    /**
     * 19:00 on 2026-09-08 in New York is 06:00 on 2026-09-09 in Ho Chi Minh City. The row shows
     * the wall clock of New York, so its day must be "today" in New York as well.
     */
    @Test
    fun `the day is counted in the zone of the item`() {
        val lateNow = Instant.parse("2026-09-08T18:00:00.000Z")
        val inNewYork = event("1", startAt = "2026-09-08T23:00:00.000Z", zone = newYork)
        val inHoChiMinh = reminder("2", date = LocalDate(2026, 9, 9), time = LocalTime(8, 0))

        assertEquals(
            listOf(
                UpcomingItem(inNewYork, LocalDate(2026, 9, 8), LocalTime(19, 0), UpcomingDay.Today),
                UpcomingItem(inHoChiMinh, LocalDate(2026, 9, 9), LocalTime(8, 0), UpcomingDay.Today),
            ),
            upcomingItems(listOf(inHoChiMinh, inNewYork), lateNow, limit = 3),
        )
    }

    /**
     * The order is the order of the instants. By wall clock the New York event (2026-09-08 20:00)
     * is before the reminder (2026-09-09 02:00), and that is the wrong order: the reminder is five
     * hours earlier.
     */
    @Test
    fun `two zones sort by the instant, not by the wall clock`() {
        val lateNow = Instant.parse("2026-09-08T18:00:00.000Z")
        val inNewYork = event("1", startAt = "2026-09-09T00:00:00.000Z", zone = newYork)
        val inHoChiMinh = reminder("2", date = LocalDate(2026, 9, 9), time = LocalTime(2, 0))

        assertEquals(
            listOf("2", "1"),
            upcomingItems(listOf(inNewYork, inHoChiMinh), lateNow, limit = 3).map { it.item.id },
        )
    }
}
