package com.dong.remna.core.common

import com.dong.remna.core.domain.calendar.CalendarDraft
import com.dong.remna.core.domain.calendar.CalendarField

/**
 * Port of `expo/src/lib/calendar-draft-validation.ts`.
 *
 * Every message is the shipped one, word for word, as a [FieldMessage]. Two checks are **added**,
 * both taken from the server so the client refuses what the server would refuse instead of
 * learning about it from a 422: [FieldMessage.Key.LocalStartInvalid] and
 * [FieldMessage.Key.LocalEndInvalid], for a wall-clock time that does not exist in the draft's zone
 * (see [existsIn]).
 *
 * The lengths are `calendar.schemas.ts`'s: title 200, location 500, notes 5 000, reminder 0–10 080.
 * Note that location and notes are measured **untrimmed** — Expo does, and tightening it here would
 * reject a draft the server accepts.
 */
fun validateCalendarDraft(draft: CalendarDraft): Map<CalendarField, FieldMessage> {
    val errors = mutableMapOf<CalendarField, FieldMessage>()

    val title = draft.title?.trim().orEmpty()
    when {
        title.isEmpty() -> errors[CalendarField.Title] = FieldMessage.Key.TitleRequired
        title.length > TITLE_MAX -> errors[CalendarField.Title] = FieldMessage.Key.TitleTooLong
    }

    checkDate(draft.startDate, CalendarField.StartDate, FieldMessage.Key.StartDateRequired, errors)
    checkTime(draft.startTime, CalendarField.StartTime, FieldMessage.Key.StartTimeRequired, errors)
    checkDate(draft.endDate, CalendarField.EndDate, FieldMessage.Key.EndDateRequired, errors)
    checkTime(draft.endTime, CalendarField.EndTime, FieldMessage.Key.EndTimeRequired, errors)

    val zone = zoneOf(draft)
    if (zone == null) errors[CalendarField.TimeZone] = FieldMessage.Key.TimeZoneInvalid

    if (draft.location.orEmpty().length > LOCATION_MAX) {
        errors[CalendarField.Location] = FieldMessage.Key.LocationTooLong
    }
    if (draft.notes.orEmpty().length > NOTES_MAX) errors[CalendarField.Notes] = FieldMessage.Key.NotesTooLong

    val reminder = draft.reminderMinutesBeforeStart
    if (reminder != null && (reminder < 0 || reminder > REMINDER_MAX)) {
        errors[CalendarField.ReminderMinutesBeforeStart] = FieldMessage.Key.ReminderOutOfRange
    }

    // Everything below needs both ends parsed and a real zone, so it only runs once they are clean.
    val startClean = CalendarField.StartDate !in errors && CalendarField.StartTime !in errors
    val endClean = CalendarField.EndDate !in errors && CalendarField.EndTime !in errors
    if (zone == null || !startClean || !endClean) return errors

    // A local time inside a spring-forward gap never happens. The server says so; so does this, in
    // the server's own words, rather than silently letting the zone shift it to another hour.
    val start = localDateTimeOf(draft.startDate, draft.startTime)
    val end = localDateTimeOf(draft.endDate, draft.endTime)
    if (start != null && !existsIn(start, zone)) errors[CalendarField.StartDate] = FieldMessage.Key.LocalStartInvalid
    if (end != null && !existsIn(end, zone)) errors[CalendarField.EndDate] = FieldMessage.Key.LocalEndInvalid
    if (CalendarField.StartDate in errors || CalendarField.EndDate in errors) return errors

    // Resolved through the zone, so this is the same question the server asks with Luxon. Expo
    // compares the raw strings, which can disagree around a transition.
    if (!endIsAfterStart(draft)) errors[CalendarField.EndTime] = FieldMessage.Key.EndBeforeStart

    return errors
}

private fun checkDate(
    value: String?,
    field: CalendarField,
    required: FieldMessage,
    errors: MutableMap<CalendarField, FieldMessage>,
) {
    when {
        value.isNullOrEmpty() -> errors[field] = required
        parseIsoDate(value) == null -> errors[field] = FieldMessage.Key.DateFormat
    }
}

private fun checkTime(
    value: String?,
    field: CalendarField,
    required: FieldMessage,
    errors: MutableMap<CalendarField, FieldMessage>,
) {
    when {
        value.isNullOrEmpty() -> errors[field] = required
        parseClockTime(value) == null -> errors[field] = FieldMessage.Key.TimeFormat
    }
}

// The validators return keys, not text, so they stay plain Kotlin and their tests need no Android.
// The English and Vietnamese text of each key is in `res/values*/strings_fields.xml`.
// Server `fieldErrors` for these fields arrive as `FieldMessage.Server` and show as they are.
private const val TITLE_MAX = 200
private const val LOCATION_MAX = 500
private const val NOTES_MAX = 5_000
private const val REMINDER_MAX = 10_080
