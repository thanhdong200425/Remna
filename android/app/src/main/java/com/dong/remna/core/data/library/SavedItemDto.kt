package com.dong.remna.core.data.library

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * The saved-item bodies, as the backend's `calendar.handler.ts` and `vocabulary.handler.ts` build
 * them.
 *
 * These are **response** DTOs, so unlike the request bodies in `CalendarApiDto.kt` they may carry
 * defaults: the no-defaults rule there exists because the backend declares request fields
 * `.nullable()` rather than `.optional()`, and a dropped key is a 422. Nothing here is ever encoded.
 *
 * Every item route answers with the same envelope the analyze call uses for an already-saved
 * screenshot: `{ outcome: "existing_item", kind, reused: true, item }`. `GET /items` returns an
 * array of those envelopes, of every kind, not an array of items.
 *
 * `screenshot` is the one key that can be missing rather than null. The list builds each envelope
 * with no access argument, and `JSON.stringify` drops an `undefined` value — so a list row has no
 * `screenshot` key at all, which is why the library list cannot show thumbnails.
 */
@Serializable
data class ScreenshotAccessDto(val url: String, val accessToken: String)

@Serializable
data class CalendarItemDto(
    val id: String,
    val title: String,
    val startAt: String,
    val endAt: String,
    val timeZone: String,
    val location: String? = null,
    val notes: String? = null,
    val reminderMinutesBeforeStart: Int? = null,
    val androidCalendarId: String,
    val androidEventId: String,
    val createdAt: String,
    val screenshot: ScreenshotAccessDto? = null,
)

@Serializable
data class VocabularyItemDto(
    val id: String,
    val term: String,
    val definition: String,
    val partOfSpeech: String? = null,
    val pronunciation: String? = null,
    val example: String? = null,
    val sourceSentence: String? = null,
    val createdAt: String,
    val screenshot: ScreenshotAccessDto? = null,
    /** Null for a word that is not in Anki, and for a backend from before step 2. */
    val ankiNoteId: String? = null,
)

/** A saved place. `place.schemas.ts` (`placeItemPayloadSchema`) is the contract. */
@Serializable
data class PlaceItemDto(
    val id: String,
    val name: String? = null,
    val address: String? = null,
    val note: String? = null,
    val createdAt: String,
    val screenshot: ScreenshotAccessDto? = null,
)

/** A saved contact. `contact.schemas.ts` (`contactItemPayloadSchema`) is the contract. */
@Serializable
data class ContactItemDto(
    val id: String,
    val name: String,
    val company: String? = null,
    val jobTitle: String? = null,
    val phones: List<String> = emptyList(),
    val emails: List<String> = emptyList(),
    val createdAt: String,
    val screenshot: ScreenshotAccessDto? = null,
)

/**
 * A saved task. `task.schemas.ts` (`taskItemPayloadSchema`) is the contract. [calendarEventId] is
 * `Item.externalId`: null until the app added the task to the calendar.
 */
@Serializable
data class TaskItemDto(
    val id: String,
    val title: String,
    val dueDate: String? = null,
    val dueTime: String? = null,
    val timeZone: String,
    val note: String? = null,
    val createdAt: String,
    val screenshot: ScreenshotAccessDto? = null,
    val calendarEventId: String? = null,
)

/** A saved reminder. `reminder.schemas.ts` (`reminderItemPayloadSchema`) is the contract. */
@Serializable
data class ReminderItemDto(
    val id: String,
    val title: String,
    val date: String,
    val time: String,
    val timeZone: String,
    val note: String? = null,
    val createdAt: String,
    val screenshot: ScreenshotAccessDto? = null,
    val calendarEventId: String? = null,
)

/** A saved note. `note.schemas.ts` (`noteItemPayloadSchema`) is the contract. */
@Serializable
data class NoteItemDto(
    val id: String,
    val title: String? = null,
    val text: String? = null,
    val links: List<String> = emptyList(),
    val createdAt: String,
    val screenshot: ScreenshotAccessDto? = null,
)

/** The body of `PUT /items/{id}/anki-note`. [noteId] is the id AnkiDroid gave the note. */
@Serializable
data class AnkiNoteLinkDto(val noteId: String)

/** The body of `PUT /items/{id}/calendar-event`. [eventId] is a `CalendarContract.Events._ID`. */
@Serializable
data class CalendarEventLinkDto(val eventId: String)

/**
 * One saved item of any kind, as every item route wraps it.
 *
 * [item] stays a [JsonObject] because its shape depends on [kind], the same reason
 * `AnalyzeResponseDto.draft` does. `SavedItemMapper` picks the DTO to decode it with.
 */
@Serializable
data class SavedItemEnvelopeDto(val kind: String, val item: JsonObject)
