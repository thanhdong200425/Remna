package com.dong.remna.core.common

import com.dong.remna.core.domain.calendar.CalendarDraft
import com.dong.remna.core.domain.calendar.CalendarField

/**
 * Port of `expo/src/lib/calendar-draft-validation.ts`.
 *
 * Every message is the shipped one, word for word, because the draft form is a parity target for
 * copy as much as for behaviour. Two checks are **added**, both taken from the server so the client
 * refuses what the server would refuse instead of learning about it from a 422:
 * `LOCAL_START_INVALID` and `LOCAL_END_INVALID`, for a wall-clock time that does not exist in the
 * draft's zone (see [existsIn]).
 *
 * The lengths are `calendar.schemas.ts`'s: title 200, location 500, notes 5 000, reminder 0–10 080.
 * Note that location and notes are measured **untrimmed** — Expo does, and tightening it here would
 * reject a draft the server accepts.
 */
fun validateCalendarDraft(draft: CalendarDraft): Map<CalendarField, String> {
    val errors = mutableMapOf<CalendarField, String>()

    val title = draft.title?.trim().orEmpty()
    when {
        title.isEmpty() -> errors[CalendarField.Title] = TITLE_REQUIRED
        title.length > TITLE_MAX -> errors[CalendarField.Title] = TITLE_TOO_LONG
    }

    checkDate(draft.startDate, CalendarField.StartDate, START_DATE_REQUIRED, errors)
    checkTime(draft.startTime, CalendarField.StartTime, START_TIME_REQUIRED, errors)
    checkDate(draft.endDate, CalendarField.EndDate, END_DATE_REQUIRED, errors)
    checkTime(draft.endTime, CalendarField.EndTime, END_TIME_REQUIRED, errors)

    val zone = zoneOf(draft)
    if (zone == null) errors[CalendarField.TimeZone] = TIMEZONE_INVALID

    if (draft.location.orEmpty().length > LOCATION_MAX) errors[CalendarField.Location] = LOCATION_TOO_LONG
    if (draft.notes.orEmpty().length > NOTES_MAX) errors[CalendarField.Notes] = NOTES_TOO_LONG

    val reminder = draft.reminderMinutesBeforeStart
    if (reminder != null && (reminder < 0 || reminder > REMINDER_MAX)) {
        errors[CalendarField.ReminderMinutesBeforeStart] = REMINDER_OUT_OF_RANGE
    }

    // Everything below needs both ends parsed and a real zone, so it only runs once they are clean.
    val startClean = CalendarField.StartDate !in errors && CalendarField.StartTime !in errors
    val endClean = CalendarField.EndDate !in errors && CalendarField.EndTime !in errors
    if (zone == null || !startClean || !endClean) return errors

    // A local time inside a spring-forward gap never happens. The server says so; so does this, in
    // the server's own words, rather than silently letting the zone shift it to another hour.
    val start = localDateTimeOf(draft.startDate, draft.startTime)
    val end = localDateTimeOf(draft.endDate, draft.endTime)
    if (start != null && !existsIn(start, zone)) errors[CalendarField.StartDate] = LOCAL_START_INVALID
    if (end != null && !existsIn(end, zone)) errors[CalendarField.EndDate] = LOCAL_END_INVALID
    if (CalendarField.StartDate in errors || CalendarField.EndDate in errors) return errors

    // Resolved through the zone, so this is the same question the server asks with Luxon. Expo
    // compares the raw strings, which can disagree around a transition.
    if (!endIsAfterStart(draft)) errors[CalendarField.EndTime] = END_BEFORE_START

    return errors
}

private fun checkDate(
    value: String?,
    field: CalendarField,
    required: String,
    errors: MutableMap<CalendarField, String>,
) {
    when {
        value.isNullOrEmpty() -> errors[field] = required
        parseIsoDate(value) == null -> errors[field] = DATE_FORMAT
    }
}

private fun checkTime(
    value: String?,
    field: CalendarField,
    required: String,
    errors: MutableMap<CalendarField, String>,
) {
    when {
        value.isNullOrEmpty() -> errors[field] = required
        parseClockTime(value) == null -> errors[field] = TIME_FORMAT
    }
}

private const val TITLE_MAX = 200
private const val LOCATION_MAX = 500
private const val NOTES_MAX = 5_000
private const val REMINDER_MAX = 10_080

/**
 * Field messages, inline rather than in `strings.xml` on purpose.
 *
 * `DomainError.Api.fieldErrors` delivers the server's copy for these same fields as plain strings,
 * and the form renders whichever arrived last. Splitting the two halves across a resource file and a
 * network response would make the screen show two different voices for one field. Remna is
 * English-first (`AGENTS.md`), and these stay beside the rules that produce them.
 */
internal const val TITLE_REQUIRED = "Title is required."
internal const val TITLE_TOO_LONG = "Use 200 characters or fewer."
internal const val START_DATE_REQUIRED = "Start date is required."
internal const val START_TIME_REQUIRED = "Start time is required."
internal const val END_DATE_REQUIRED = "End date is required."
internal const val END_TIME_REQUIRED = "End time is required."
internal const val DATE_FORMAT = "Use YYYY-MM-DD."
internal const val TIME_FORMAT = "Use 24-hour HH:mm."
internal const val TIMEZONE_INVALID = "Enter a valid IANA timezone."
internal const val LOCATION_TOO_LONG = "Use 500 characters or fewer."
internal const val NOTES_TOO_LONG = "Use 5,000 characters or fewer."
internal const val REMINDER_OUT_OF_RANGE = "Enter 0 to 10,080 minutes."
internal const val END_BEFORE_START = "End must be after start."

/** The server's wording, from `calendar-draft.service.ts`, for a moment its zone does not contain. */
internal const val LOCAL_START_INVALID = "Enter a valid local start date and time."
internal const val LOCAL_END_INVALID = "Enter a valid local end date and time."
