package com.dong.remna.core.domain.calendar

/**
 * A calendar Remna is allowed to write into, as `CalendarContract` describes it.
 *
 * [id] is a `CalendarContract.Calendars._ID`. It is a device-local number with no meaning anywhere
 * else, which is why the chosen one lives in DataStore and is excluded from backup.
 */
data class WritableCalendar(val id: String, val title: String, val accountName: String, val isPrimary: Boolean)

/**
 * Everything `CalendarContract` needs to insert one event.
 *
 * [startAtEpochMillis] / [endAtEpochMillis] come from the **server's** reservation, never from the
 * draft's wall-clock strings. The server resolved them in the draft's own zone; resolving them again
 * on the device would drift for any event that is not in the phone's zone.
 *
 * [reminderMinutesBeforeStart] null means no reminder at all. Zero means one **at** the start time,
 * which is a different thing and a real choice the model can return.
 *
 * An [allDay] event starts and ends at midnight UTC, and its [timeZone] is `UTC`: that is how
 * `CalendarContract` stores a day that is the same day in every zone.
 */
data class NewCalendarEvent(
    val title: String,
    val startAtEpochMillis: Long,
    val endAtEpochMillis: Long,
    val timeZone: String,
    val location: String?,
    val notes: String?,
    val reminderMinutesBeforeStart: Int?,
    val allDay: Boolean = false,
)

/**
 * How a confirm ended.
 *
 * Both cases leave the flow empty and send the user Home; they differ only in what the snackbar
 * says, which is why they are separate rather than a nullable flag.
 */
sealed interface ConfirmOutcome {
    /** The event was created and the item finalized. */
    data class Saved(val itemId: String) : ConfirmOutcome

    /**
     * The server already had a confirmed item for this analysis, so nothing was created.
     *
     * Reachable when the same analysis was confirmed elsewhere — the Expo app on the same phone, for
     * instance, which shares this backend. Expo does not handle it and would show a parse failure.
     */
    data class AlreadySaved(val itemId: String) : ConfirmOutcome
}

/** What [com.dong.remna.core.domain.analysis.AnalysisFlowRepository.pruneExpiredFlow] threw away. */
enum class PruneResult {
    /** Nothing was expired. The overwhelmingly common answer. */
    Nothing,

    /** An expired draft was dropped. The user is deliberately not told: nothing of theirs existed. */
    DroppedDraft,

    /**
     * An expired draft was dropped **and** a real calendar event was deleted with it.
     *
     * Only returned after the server answered `ANALYSIS_NOT_FOUND`. The local expiry alone is never
     * enough to delete an event — see [FinishedSaving].
     *
     * The user is told about this one. Removing something from a person's calendar without a word
     * would read as a bug, whoever caused it.
     */
    DeletedOrphanedEvent,

    /**
     * The same, except the event could not be deleted — usually a calendar permission that has gone.
     *
     * The flow is cleared anyway: its draft no longer exists on the server, so keeping it would only
     * offer the user a **Resume draft** button that can never save. The user is told what is left
     * behind, because this is the last moment anything knows that event's id.
     */
    OrphanedEventLeft,

    /**
     * The flow looked expired, but its pending event was saved on the server. The event stays.
     *
     * This happens when finalize worked on the server but the app never got the response. The
     * stored `expiresAt` is then old, because the server only removes the expiry when it saves the
     * item. The user is told once, because the last thing they saw was "Retry saving".
     */
    FinishedSaving,
}
