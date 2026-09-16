package com.dong.remna.core.data.library

import kotlinx.serialization.Serializable

/**
 * The saved-item bodies, as `calendar-item.service.ts` and `vocabulary-item.service.ts` build them.
 *
 * These are **response** DTOs, so unlike the request bodies in `CalendarApiDto.kt` they may carry
 * defaults: the no-defaults rule there exists because the backend declares request fields
 * `.nullable()` rather than `.optional()`, and a dropped key is a 422. Nothing here is ever encoded.
 *
 * Both routes answer with the same envelope the analyze call uses for an already-saved screenshot:
 * `{ outcome: "existing_item", kind, reused: true, item }`. The list routes return an array of
 * those envelopes, not an array of items.
 *
 * `screenshot` is the one key that can be missing rather than null. The list mapper calls
 * `mapExisting(item)` with no access argument, and `JSON.stringify` drops an `undefined` value — so
 * a list row has no `screenshot` key at all, which is why the library list cannot show thumbnails.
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
)

@Serializable
data class CalendarItemDetailDto(val item: CalendarItemDto)

@Serializable
data class VocabularyItemDetailDto(val item: VocabularyItemDto)
