@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.testing

import com.dong.remna.core.data.library.CalendarItemDto
import com.dong.remna.core.data.library.SavedItemEnvelopeDto
import com.dong.remna.core.data.library.VocabularyItemDto
import com.dong.remna.core.data.network.NetworkModule
import com.dong.remna.core.domain.library.SavedItem
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * Saved items for the library suites, in both shapes.
 *
 * The values mirror `expo/src/lib/__tests__/library-grouping-test.ts` and `saved-items-test.ts` so
 * the ported assertions can be compared against their originals line by line.
 */
object SavedItemFixtures {

    /** Asia/Ho_Chi_Minh is UTC+7 all year, so no test here can be moved by a DST change. */
    val ZONE: TimeZone = TimeZone.of("Asia/Ho_Chi_Minh")

    fun event(
        id: String,
        title: String = "Event $id",
        createdAt: String = "2026-09-04T00:00:00.000Z",
        location: String? = null,
        notes: String? = null,
    ): SavedItem.Event = SavedItem.Event(
        id = id,
        title = title,
        startAt = Instant.parse("2026-09-08T02:00:00.000Z"),
        endAt = Instant.parse("2026-09-08T03:00:00.000Z"),
        timeZone = ZONE,
        location = location,
        notes = notes,
        reminderMinutesBeforeStart = 30,
        androidCalendarId = "1",
        androidEventId = "event-$id",
        createdAt = Instant.parse(createdAt),
    )

    fun word(
        id: String,
        term: String = "Word $id",
        createdAt: String = "2026-09-03T00:00:00.000Z",
        definition: String = "Present everywhere at once.",
        partOfSpeech: String? = "adjective",
        example: String? = null,
        sourceSentence: String? = null,
    ): SavedItem.Word = SavedItem.Word(
        id = id,
        term = term,
        definition = definition,
        partOfSpeech = partOfSpeech,
        pronunciation = null,
        example = example,
        sourceSentence = sourceSentence,
        createdAt = Instant.parse(createdAt),
    )

    fun eventDto(
        id: String,
        title: String = "Event $id",
        createdAt: String = "2026-09-04T00:00:00.000Z",
        screenshot: com.dong.remna.core.data.library.ScreenshotAccessDto? = null,
    ): CalendarItemDto = CalendarItemDto(
        id = id,
        title = title,
        startAt = "2026-09-08T02:00:00.000Z",
        endAt = "2026-09-08T03:00:00.000Z",
        timeZone = "Asia/Ho_Chi_Minh",
        location = null,
        notes = null,
        reminderMinutesBeforeStart = 30,
        androidCalendarId = "1",
        androidEventId = "event-$id",
        createdAt = createdAt,
        screenshot = screenshot,
    )

    fun wordDto(
        id: String,
        term: String = "Word $id",
        createdAt: String = "2026-09-03T00:00:00.000Z",
        screenshot: com.dong.remna.core.data.library.ScreenshotAccessDto? = null,
    ): VocabularyItemDto = VocabularyItemDto(
        id = id,
        term = term,
        definition = "A definition.",
        partOfSpeech = null,
        pronunciation = null,
        example = null,
        sourceSentence = null,
        createdAt = createdAt,
        screenshot = screenshot,
    )

    /**
     * A DTO wrapped the way every item route answers, encoded with the app's own [Json] so the
     * `item` object carries exactly the keys the backend would send.
     */
    fun envelope(dto: CalendarItemDto): SavedItemEnvelopeDto = SavedItemEnvelopeDto(
        kind = "calendar",
        item = JSON.encodeToJsonElement(CalendarItemDto.serializer(), dto).jsonObject,
    )

    fun envelope(dto: VocabularyItemDto): SavedItemEnvelopeDto = SavedItemEnvelopeDto(
        kind = "vocabulary",
        item = JSON.encodeToJsonElement(VocabularyItemDto.serializer(), dto).jsonObject,
    )

    /** The same instance the app decodes responses with. */
    val JSON: Json = NetworkModule.providesJson()
}
