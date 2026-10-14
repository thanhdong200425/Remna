@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.common

import com.dong.remna.core.domain.library.SavedItem
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** How near the day of an upcoming item is. Home writes "Today" and "Tomorrow" in place of the date. */
enum class UpcomingDay {
    Today,
    Tomorrow,
    Later,
}

/**
 * A saved item that is still to come. [date] and [time] are wall-clock values in the zone of the
 * item, like every date the item screens show. [time] is null for a task with only a due date.
 */
data class UpcomingItem(val item: SavedItem, val date: LocalDate, val time: LocalTime?, val day: UpcomingDay)

/**
 * The rows of Home's "Up next": the saved items that happen at [now] or later, the soonest first,
 * and at most [limit] of them.
 *
 * - An event counts from its start. An event that has started is not "next" any more.
 * - A reminder, and a task with a due time, count at that time in their own zone.
 * - A task with only a due date counts for that whole day, and it sorts at the start of the day.
 * - A task with no due date has no time, so it is never here. The same holds for a word, a place,
 *   a contact and a note.
 *
 * Every comparison is between instants, or between days in the zone of the item. A wall-clock
 * string comparison would give the wrong order for two items in different zones.
 */
fun upcomingItems(items: List<SavedItem>, now: Instant, limit: Int): List<UpcomingItem> = items
    .mapNotNull { it.occurrence() }
    .filter { it.isUpcoming(now) }
    // `sortedBy` is stable, so two items at the same instant keep the order of the library.
    .sortedBy { it.at }
    .take(limit)
    .map { UpcomingItem(item = it.item, date = it.date, time = it.time, day = it.dayFrom(now)) }

/** When an item happens. [at] is the instant the list sorts by. */
private class Occurrence(
    val item: SavedItem,
    val date: LocalDate,
    val time: LocalTime?,
    val zone: TimeZone,
    val at: Instant,
) {
    fun isUpcoming(now: Instant): Boolean = if (time != null) at >= now else date >= now.dateIn(zone)

    fun dayFrom(now: Instant): UpcomingDay {
        val today = now.dateIn(zone)
        return when (date) {
            today -> UpcomingDay.Today
            today.plus(1, DateTimeUnit.DAY) -> UpcomingDay.Tomorrow
            else -> UpcomingDay.Later
        }
    }
}

// One branch per kind and no `else`: a new kind does not compile until it says if it has a time.
private fun SavedItem.occurrence(): Occurrence? = when (this) {
    is SavedItem.Event -> startAt.toLocalDateTime(timeZone).let { start ->
        Occurrence(item = this, date = start.date, time = start.time, zone = timeZone, at = startAt)
    }

    is SavedItem.Reminder -> Occurrence(
        item = this,
        date = date,
        time = time,
        zone = timeZone,
        at = LocalDateTime(date, time).toInstant(timeZone),
    )

    is SavedItem.Task -> dueDate?.let { day ->
        Occurrence(
            item = this,
            date = day,
            time = dueTime,
            zone = timeZone,
            at = dueTime?.let { LocalDateTime(day, it).toInstant(timeZone) } ?: day.atStartOfDayIn(timeZone),
        )
    }

    is SavedItem.Word, is SavedItem.Place, is SavedItem.Contact, is SavedItem.Note -> null
}

private fun Instant.dateIn(zone: TimeZone): LocalDate = toLocalDateTime(zone).date
