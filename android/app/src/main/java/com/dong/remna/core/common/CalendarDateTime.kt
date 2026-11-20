@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.common

import com.dong.remna.core.domain.calendar.CalendarDraft
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/*
 * Port of `expo/src/lib/calendar-datetime.ts`, with one deliberate correction.
 *
 * The draft stores wall-clock halves — `YYYY-MM-DD` and `HH:mm` — plus an IANA zone, because that is
 * the shape `calendar.schemas.ts` requires on the wire. **Every comparison and every span in this
 * file resolves those halves through the draft's own zone first**, for two reasons:
 *
 * - The server does. `calendar-draft.service.ts` builds both ends with Luxon in the draft timezone
 *   and rejects `end <= start` on the resolved instants. Expo compares the raw
 *   `"YYYY-MM-DDTHH:mm"` strings lexicographically, so around a daylight-saving transition the two
 *   can disagree — the client lets it through and the server answers 422.
 * - The event that eventually exists is an instant range. Its `DTSTART` / `DTEND` come from the
 *   server's `startAt` / `endAt`, so a wall-clock subtraction would label a genuinely 47-hour event
 *   "2 d". Subtracting resolved moments makes the summary line tell the truth.
 *
 * Nothing here is persisted. The stored draft keeps its string shape; these are derived values.
 *
 * Locale-aware labels are **not** here — see [CalendarLabels]. kotlinx-datetime has no locale
 * support, so that one job stays on `java.time`, and keeping it in a separate file is what lets this
 * one stay free of platform types and trivial to unit test.
 */

/** The API's own regexes, from `calendar.schemas.ts`. They are the contract, so they gate first. */
private val ISO_DATE = Regex("""^\d{4}-\d{2}-\d{2}$""")
private val CLOCK_TIME = Regex("""^([01]\d|2[0-3]):[0-5]\d$""")

/**
 * Strict `YYYY-MM-DD`. The regex settles the shape and `LocalDate.parse` settles the range, so a
 * rolled-over date like `2026-02-30` is rejected rather than silently becoming March 2nd.
 */
fun parseIsoDate(value: String?): LocalDate? {
    if (value == null || !ISO_DATE.matches(value)) return null
    return runCatching { LocalDate.parse(value) }.getOrNull()
}

/** Strict 24-hour `HH:mm`. The zero-padded hour is required: `9:00` is not accepted, `24:00` is not either. */
fun parseClockTime(value: String?): LocalTime? {
    if (value == null || !CLOCK_TIME.matches(value)) return null
    return runCatching { LocalTime.parse(value) }.getOrNull()
}

fun toIsoDate(value: LocalDate): String = value.toString()

/** `LocalTime.toString()` drops `:00` seconds but keeps them when non-zero, so build the two fields directly. */
fun toClockTime(value: LocalTime): String =
    "${value.hour.toString().padStart(2, '0')}:${value.minute.toString().padStart(2, '0')}"

/** Both halves of a wall-clock pair, or null when either is missing or malformed. */
fun localDateTimeOf(date: String?, time: String?): LocalDateTime? {
    val day = parseIsoDate(date) ?: return null
    val clock = parseClockTime(time) ?: return null
    return LocalDateTime(day, clock)
}

/**
 * Whether a wall-clock moment actually happens in [zone].
 *
 * On the morning a zone springs forward, a local time inside the skipped hour never occurs.
 * `toInstant` resolves it anyway by shifting it; Luxon on the server calls it invalid and answers
 * "Enter a valid local start date and time." kotlinx-datetime exposes no zone rules, so the
 * round trip is the check: if converting there and back does not land where it started, the moment
 * does not exist.
 *
 * Ambiguous times — the hour a zone repeats when it falls back — need no handling. Luxon accepts
 * them and so does this, so both sides already agree.
 */
fun existsIn(value: LocalDateTime, zone: TimeZone): Boolean = value.toInstant(zone).toLocalDateTime(zone) == value

/**
 * A wall-clock pair resolved into a real moment in [zone], or null when it is unusable.
 *
 * Private on purpose. Kotlin 2.2 still marks `kotlin.time.Instant` experimental, and returning one
 * would push an `@OptIn` onto every caller; nothing outside this file needs the instant itself, only
 * the [Duration] and [LocalDateTime] derived from it.
 */
private fun instantOf(date: String?, time: String?, zone: TimeZone): Instant? {
    val local = localDateTimeOf(date, time) ?: return null
    if (!existsIn(local, zone)) return null
    return local.toInstant(zone)
}

/** [CalendarDraft.timeZone] as a zone, or null when the draft carries something `TimeZone` refuses. */
fun zoneOf(draft: CalendarDraft): TimeZone? = runCatching { TimeZone.of(draft.timeZone) }.getOrNull()

/**
 * Real elapsed time between the draft's two ends, or null when either end or the zone is unusable.
 *
 * Can be negative — the draft form has to describe an end that precedes its start so the validator
 * can say so. `toIsoString()` gives the ISO-8601 form, `PT47H`.
 */
fun span(draft: CalendarDraft): Duration? {
    val zone = zoneOf(draft) ?: return null
    val start = instantOf(draft.startDate, draft.startTime, zone) ?: return null
    val end = instantOf(draft.endDate, draft.endTime, zone) ?: return null
    return end - start
}

/**
 * The server's cross-field rule, asked locally: is the end strictly after the start?
 *
 * Answers false when anything is missing, so the caller checks it only once the four date and time
 * fields are otherwise clean — exactly as `validateCalendarDraft` does.
 */
fun endIsAfterStart(draft: CalendarDraft): Boolean {
    val held = span(draft) ?: return false
    return held > Duration.ZERO
}

/**
 * Where the end lands when the start moves and the event keeps its length.
 *
 * Elapsed time is held, not wall-clock time, which is what the zone-resolved span buys: a two-day
 * event dragged across a transition stays two real days, and the calendar event it becomes does not
 * change length because the user only touched the start. Null when the new start does not exist in
 * [zone], in which case the caller leaves the end alone.
 */
fun shiftedEnd(startDate: String?, startTime: String?, held: Duration, zone: TimeZone): LocalDateTime? {
    val start = instantOf(startDate, startTime, zone) ?: return null
    return (start + held).toLocalDateTime(zone)
}

/**
 * What a picker should open on: the draft's own value, falling back per half to [now].
 *
 * The two halves fall back independently, so a draft that knows the date but not the time still
 * opens the date picker on the right day. The time fallback forces minutes to zero — `now` to the
 * nearest minute would be an odd default to offer for an event.
 */
fun pickerDateTime(date: String?, time: String?, now: LocalDateTime): LocalDateTime {
    val day = parseIsoDate(date) ?: now.date
    val clock = parseClockTime(time) ?: LocalTime(now.hour, 0)
    return LocalDateTime(day, clock)
}

/**
 * The unit words of [formatDuration]. The defaults are the English ones; the UI passes the words of
 * the app language from `strings.xml` (`duration_unit_*`).
 */
data class DurationUnits(val minutes: String = "min", val hours: String = "hr", val days: String = "d")

/**
 * The compact length shown under the start row: `45 min`, `1 hr 30 min`, `2 d`, `1 d 1 hr`
 * (`2 giờ 30 phút` in Vietnamese).
 *
 * Null for anything non-positive, because an end that is missing or precedes its start has no length
 * worth printing — the validator is what says so.
 *
 * The function stays free of Android, so the unit words come in as [units]. The days branch drops
 * leftover minutes on purpose; the Jest suite asserts it.
 */
fun formatDuration(held: Duration?, units: DurationUnits = DurationUnits()): String? {
    if (held == null || held <= Duration.ZERO) return null
    val minutes = held.inWholeMinutes
    if (minutes < MINUTES_PER_HOUR) return "$minutes ${units.minutes}"

    val hours = minutes / MINUTES_PER_HOUR
    val restMinutes = minutes % MINUTES_PER_HOUR
    if (hours < HOURS_PER_DAY) {
        return if (restMinutes == 0L) "$hours ${units.hours}" else "$hours ${units.hours} $restMinutes ${units.minutes}"
    }

    val days = hours / HOURS_PER_DAY
    val restHours = hours % HOURS_PER_DAY
    return if (restHours == 0L) "$days ${units.days}" else "$days ${units.days} $restHours ${units.hours}"
}

/** Convenience for the reminder chips and anywhere else counting in whole minutes. */
fun Int.minutesDuration(): Duration = this.minutes

private const val MINUTES_PER_HOUR = 60L
private const val HOURS_PER_DAY = 24L
