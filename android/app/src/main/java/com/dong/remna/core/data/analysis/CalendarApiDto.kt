package com.dong.remna.core.data.analysis

import com.dong.remna.core.domain.calendar.CalendarDraft
import kotlinx.serialization.Serializable

/**
 * The wire shapes for reserve and finalize. `calendar.schemas.ts` is the contract.
 *
 * **None of the request fields carry a default, and that is load-bearing.** `reservationDraftSchema`
 * declares every key `.nullable()` rather than `.optional()`, so the server requires the key to be
 * present even when its value is null — omitting `location` is a 422, not a default. Two
 * kotlinx.serialization settings would quietly drop those keys:
 *
 * - `explicitNulls = false` omits nulls on encoding. [com.dong.remna.core.data.network.NetworkModule]
 *   turns it off for exactly this reason, with the same note.
 * - `encodeDefaults` is false by default, so a property whose value *equals its default* is skipped
 *   too. Declaring no defaults here is what closes that second hole.
 *
 * `CalendarApiDtoTest` pins both, because either one failing is a 422 that looks like a server bug.
 */
@Serializable
data class ReservationDraftDto(
    val title: String?,
    val startDate: String?,
    val startTime: String?,
    val endDate: String?,
    val endTime: String?,
    val timeZone: String,
    val location: String?,
    val notes: String?,
    val reminderMinutesBeforeStart: Int?,
)

/** `{androidCalendarId, androidEventId}` — the whole finalize body. */
@Serializable
data class FinalizeCalendarDto(val androidCalendarId: String, val androidEventId: String)

/**
 * What `POST /analyses/{id}/reservation` answers, which is one of two different things.
 *
 * Normally a reservation: `status: "reserved"` with the resolved [startAt] / [endAt]. But
 * `AnalysisService.reserve` returns the saved-item envelope instead when the analysis has already
 * been confirmed, so [item] and [outcome] are how that case arrives. Every field is nullable because
 * each shape leaves the other's fields out.
 *
 * The server also echoes its normalized `draft`, which is deliberately not declared: nothing here
 * needs it, and `ignoreUnknownKeys` drops it.
 */
@Serializable
data class CalendarReserveResponseDto(
    val outcome: String? = null,
    val status: String? = null,
    val analysisId: String? = null,
    val startAt: String? = null,
    val endAt: String? = null,
    val item: SavedItemRefDto? = null,
)

/**
 * What finalize answers, for **both** kinds: the saved item, wrapped in the same `existing_item`
 * envelope every single-item read uses.
 *
 * Only the id is declared. The body also carries a freshly minted screenshot token, and taking it
 * here would spend it on a screen that never shows a screenshot — the same reasoning
 * [com.dong.remna.core.domain.analysis.AnalyzeOutcome.ExistingItem] records.
 */
@Serializable
data class FinalizeEnvelopeDto(val outcome: String? = null, val item: SavedItemRefDto? = null)

/** The draft as the reservation endpoint wants it: [CalendarDraft] minus the two advisory lists. */
fun CalendarDraft.toReservationDraftDto(): ReservationDraftDto = ReservationDraftDto(
    title = title,
    startDate = startDate,
    startTime = startTime,
    endDate = endDate,
    endTime = endTime,
    timeZone = timeZone,
    location = location,
    notes = notes,
    reminderMinutesBeforeStart = reminderMinutesBeforeStart,
)
