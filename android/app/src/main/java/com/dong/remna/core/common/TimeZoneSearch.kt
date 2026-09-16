@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.common

import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.offsetAt
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/**
 * The rows behind the timezone sheet, and the matcher that filters them.
 *
 * New code with no Expo counterpart: the shipping app asks the user to *type* an IANA id into a
 * plain text box, which is rough on a phone and turns one wrong character into a blocked confirm.
 * A picker was approved on 2026-09-13 to replace it.
 *
 * Pure, and free of Android types, so the matching rules are unit-testable on their own. The zone
 * list is the only part that reads a clock, and it is built once when the sheet opens.
 */
data class TimeZoneOption(
    val id: String,
    /** What the row shows on the right: `GMT+7`, `GMT-3:30`, `GMT`. */
    val offsetLabel: String,
    /** Everything a query is matched against, pre-lowered and joined. Built by [timeZoneOptionOf]. */
    val searchText: String,
) {
    /** What the row shows on the left: `Asia/Ho_Chi_Minh` reads better as `Asia / Ho Chi Minh`. */
    val displayName: String get() = id.replace('_', ' ').replace("/", " / ")
}

/**
 * Every zone the device knows, alphabetically, with the offset each one is on **right now**.
 *
 * "Right now" matters and is the honest choice: a zone's offset changes with the season, and a
 * list showing New York as GMT-5 in July would be wrong. The sheet is short-lived, so a value read
 * once at open time cannot drift while it is on screen.
 */
fun timeZoneOptions(): List<TimeZoneOption> {
    val now = Clock.System.now()
    return TimeZone.availableZoneIds
        .sorted()
        .mapNotNull { id ->
            val zone = runCatching { TimeZone.of(id) }.getOrNull() ?: return@mapNotNull null
            // offsetAt is a top-level extension in kotlinx-datetime 0.7.x, not a member of TimeZone.
            timeZoneOptionOf(id, zone.offsetAt(now))
        }
}

/** Split out from [timeZoneOptions] so tests can build a row without depending on today's date. */
fun timeZoneOptionOf(id: String, offset: UtcOffset): TimeZoneOption {
    val label = offsetLabelOf(offset)
    return TimeZoneOption(
        id = id,
        offsetLabel = label,
        // Four spellings of the same row, so one substring pass can match a place or a number.
        // `Asia/Ho_Chi_Minh` is searchable as "asia ho chi minh" and as the raw id someone might
        // paste or half-remember, and its offset as "gmt+7", "+07:00" or a bare "7".
        searchText = listOf(
            id,
            id.replace('_', ' ').replace('/', ' '),
            label,
            offset.toString(),
        ).joinToString(" ").lowercase(),
    )
}

/**
 * `GMT+7`, `GMT-3:30`, `GMT`.
 *
 * Minutes appear only when a zone actually has them — India, Nepal, Newfoundland — so the common
 * case stays short. Seconds are ignored: no zone has used them since 1972.
 */
fun offsetLabelOf(offset: UtcOffset): String {
    val totalMinutes = offset.totalSeconds / SECONDS_PER_MINUTE
    if (totalMinutes == 0) return "GMT"
    val sign = if (totalMinutes < 0) "-" else "+"
    val hours = kotlin.math.abs(totalMinutes) / MINUTES_PER_HOUR_INT
    val minutes = kotlin.math.abs(totalMinutes) % MINUTES_PER_HOUR_INT
    return if (minutes == 0) {
        "GMT$sign$hours"
    } else {
        "GMT$sign$hours:${minutes.toString().padStart(2, '0')}"
    }
}

/**
 * Filters [options] by [query], matching a word or a number.
 *
 * One case-insensitive substring pass over [TimeZoneOption.searchText], so `ho chi`, `saigon`'s
 * absence, `+7`, `07:00` and a bare `7` all behave the way someone typing them would expect. A blank
 * query returns everything rather than nothing — the sheet opens before the user has typed.
 */
fun searchTimeZones(options: List<TimeZoneOption>, query: String): List<TimeZoneOption> {
    val needle = query.trim().lowercase()
    if (needle.isEmpty()) return options
    return options.filter { option -> option.searchText.contains(needle) }
}

private const val SECONDS_PER_MINUTE = 60
private const val MINUTES_PER_HOUR_INT = 60
