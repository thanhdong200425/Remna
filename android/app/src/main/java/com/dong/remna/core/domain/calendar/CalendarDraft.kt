package com.dong.remna.core.domain.calendar

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A field of the calendar draft form. Direct port of `CalendarField` in
 * `expo/src/types/calendar.ts`; the serial names are the keys the backend uses in
 * `needsReviewFields` and in the `fieldErrors` map.
 */
@Serializable
enum class CalendarField {
    @SerialName("title")
    Title,

    @SerialName("startDate")
    StartDate,

    @SerialName("startTime")
    StartTime,

    @SerialName("endDate")
    EndDate,

    @SerialName("endTime")
    EndTime,

    @SerialName("timeZone")
    TimeZone,

    @SerialName("location")
    Location,

    @SerialName("notes")
    Notes,

    @SerialName("reminderMinutesBeforeStart")
    ReminderMinutesBeforeStart,
}

/** Direct port of `CalendarWarning`. Something the model noticed but could not act on. */
@Serializable
enum class CalendarWarning {
    @SerialName("multiple_events")
    MultipleEvents,

    @SerialName("past_start")
    PastStart,

    @SerialName("all_day_needs_time")
    AllDayNeedsTime,

    @SerialName("recurrence_reduced_to_single")
    RecurrenceReducedToSingle,
}

/**
 * The editable calendar draft, as the analyze response returns it.
 *
 * [startDate] / [endDate] are `YYYY-MM-DD` and [startTime] / [endTime] are `HH:mm`, both wall-clock
 * and both nullable, exactly as `calendar.schemas.ts` specifies. They are held as strings *here*
 * because this is the persisted and wire shape; PLAN.md's `LocalDate` / `LocalTime` belong to the
 * form state the draft screen edits (M2), which parses these and serializes back to the same
 * regex-checked strings.
 *
 * Every nullable field is nullable in the Expo type too. Do not tighten them.
 */
@Serializable
data class CalendarDraft(
    val title: String? = null,
    val startDate: String? = null,
    val startTime: String? = null,
    val endDate: String? = null,
    val endTime: String? = null,
    /** IANA zone. The one field the backend always resolves, so it is not nullable. */
    val timeZone: String,
    val location: String? = null,
    val notes: String? = null,
    val reminderMinutesBeforeStart: Int? = null,
    /** Fields the model was unsure of. The draft form rings these in amber. */
    val needsReviewFields: List<CalendarField> = emptyList(),
    val warnings: List<CalendarWarning> = emptyList(),
)
