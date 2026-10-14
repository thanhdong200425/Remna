@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.domain.library

import com.dong.remna.core.domain.analysis.AnalysisKind
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * Where a saved item's screenshot lives, and the one token that will open it.
 *
 * **The token is single use in practice.** The backend mints a fresh one on every single-item read
 * and overwrites the stored hash, so reading the same item twice kills the first token and any
 * image request still carrying it answers 403. Fetch the item once, load the image with the token
 * that answer carried, and never store it.
 *
 * [url] is already absolute by the time it reaches here — the data layer joins the server's
 * relative path onto the base URL, so nothing above it needs to know where the backend is.
 */
data class ScreenshotAccess(val url: String, val accessToken: String)

/**
 * One thing the user has confirmed: an event in their calendar, or a word in their library.
 *
 * Expo models this as `{ kind, item }` (`expo/src/types/analysis.ts`) because TypeScript unions
 * discriminate on a field. A sealed interface says the same thing and makes every `when` over it
 * exhaustive, so a third kind would break the build rather than fall through a branch.
 *
 * The three members they share are on the interface, because the library list only ever needs
 * those: an id to open, a timestamp to sort and group by, and whether a screenshot came with it.
 */
sealed interface SavedItem {
    val id: String
    val createdAt: Instant
    val screenshot: ScreenshotAccess?
    val kind: AnalysisKind

    /**
     * A confirmed calendar item. [androidEventId] is the event Remna created on the device, and it
     * exists nowhere else — deleting this item without deleting that event first leaves an
     * appointment in the user's calendar with nothing able to find it again.
     */
    data class Event(
        override val id: String,
        val title: String,
        val startAt: Instant,
        val endAt: Instant,
        val timeZone: TimeZone,
        val location: String?,
        val notes: String?,
        val reminderMinutesBeforeStart: Int?,
        val androidCalendarId: String,
        val androidEventId: String,
        override val createdAt: Instant,
        override val screenshot: ScreenshotAccess? = null,
    ) : SavedItem {
        override val kind: AnalysisKind get() = AnalysisKind.Calendar
    }

    /**
     * A confirmed vocabulary item.
     *
     * [ankiNoteId] is the note that holds this word in AnkiDroid, or null for a word Remnas never
     * sent. Deleting the word in Remnas is still one call: the Anki note stays, because the card
     * and its study history belong to the user in Anki.
     */
    data class Word(
        override val id: String,
        val term: String,
        val definition: String,
        val partOfSpeech: String?,
        val pronunciation: String?,
        val example: String?,
        val sourceSentence: String?,
        override val createdAt: Instant,
        override val screenshot: ScreenshotAccess? = null,
        val ankiNoteId: String? = null,
    ) : SavedItem {
        override val kind: AnalysisKind get() = AnalysisKind.Vocabulary
    }

    /**
     * A saved place. It has a [name] or an [address], and the server checks that.
     *
     * Remnas does not know if the place is in the user's map app: "Open in Maps" only opens a
     * search there. Deleting the place in Remnas is one call.
     */
    data class Place(
        override val id: String,
        val name: String?,
        val address: String?,
        val note: String?,
        override val createdAt: Instant,
        override val screenshot: ScreenshotAccess? = null,
    ) : SavedItem {
        override val kind: AnalysisKind get() = AnalysisKind.Place
    }

    /**
     * A saved contact. It has a [name] and one phone or one email, and the server checks that.
     *
     * Remnas does not know if the contact is in the Contacts app of the phone: "Add to Contacts"
     * opens the form there, and the user saves it. So deleting it in Remnas is one call, and the
     * contact of the phone stays.
     */
    data class Contact(
        override val id: String,
        val name: String,
        val company: String?,
        val jobTitle: String?,
        val phones: List<String>,
        val emails: List<String>,
        override val createdAt: Instant,
        override val screenshot: ScreenshotAccess? = null,
    ) : SavedItem {
        override val kind: AnalysisKind get() = AnalysisKind.Contact
    }

    /**
     * A saved task. It has a [title], and a [dueTime] only together with a [dueDate]. The two are
     * wall-clock values in [timeZone], the zone of the phone when the screenshot was analyzed.
     *
     * [calendarEventId] is the Android event that "Add to calendar" wrote, or null. Like the event
     * of a saved [Event], it exists only here, so a delete removes that event first.
     */
    data class Task(
        override val id: String,
        val title: String,
        val dueDate: LocalDate?,
        val dueTime: LocalTime?,
        val timeZone: TimeZone,
        val note: String?,
        override val createdAt: Instant,
        override val screenshot: ScreenshotAccess? = null,
        val calendarEventId: String? = null,
    ) : SavedItem {
        override val kind: AnalysisKind get() = AnalysisKind.Task
    }

    /**
     * A saved reminder: something to do at [date] and [time], wall-clock values in [timeZone].
     * [calendarEventId] works as in [Task].
     */
    data class Reminder(
        override val id: String,
        val title: String,
        val date: LocalDate,
        val time: LocalTime,
        val timeZone: TimeZone,
        val note: String?,
        override val createdAt: Instant,
        override val screenshot: ScreenshotAccess? = null,
        val calendarEventId: String? = null,
    ) : SavedItem {
        override val kind: AnalysisKind get() = AnalysisKind.Reminder
    }

    /**
     * A saved note. It has a [text] or a link, and the server checks that. Every link has its
     * scheme, `https://` when the screenshot gave none.
     *
     * Remnas does not know if the note is in a notes app: "Send to a notes app" only opens the
     * share sheet. Deleting the note in Remnas is one call.
     */
    data class Note(
        override val id: String,
        val title: String?,
        val text: String?,
        val links: List<String>,
        override val createdAt: Instant,
        override val screenshot: ScreenshotAccess? = null,
    ) : SavedItem {
        override val kind: AnalysisKind get() = AnalysisKind.Note
    }
}

/** A task or a reminder with [eventId] as its calendar event. Any other item comes back as it is. */
fun SavedItem.withCalendarEvent(eventId: String?): SavedItem = when (this) {
    is SavedItem.Task -> copy(calendarEventId = eventId)
    is SavedItem.Reminder -> copy(calendarEventId = eventId)
    is SavedItem.Event, is SavedItem.Word, is SavedItem.Place, is SavedItem.Contact, is SavedItem.Note -> this
}

/** The calendar event of a task or a reminder, or null for an item that has none. */
val SavedItem.calendarEventIdOrNull: String?
    get() = when (this) {
        is SavedItem.Task -> calendarEventId
        is SavedItem.Reminder -> calendarEventId
        is SavedItem.Event, is SavedItem.Word, is SavedItem.Place, is SavedItem.Contact, is SavedItem.Note -> null
    }
