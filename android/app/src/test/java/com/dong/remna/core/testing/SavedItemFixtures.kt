@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.testing

import com.dong.remna.core.data.library.CalendarItemDto
import com.dong.remna.core.data.library.ContactItemDto
import com.dong.remna.core.data.library.NoteItemDto
import com.dong.remna.core.data.library.PlaceItemDto
import com.dong.remna.core.data.library.ReminderItemDto
import com.dong.remna.core.data.library.SavedItemEnvelopeDto
import com.dong.remna.core.data.library.TaskItemDto
import com.dong.remna.core.data.library.VocabularyItemDto
import com.dong.remna.core.data.network.NetworkModule
import com.dong.remna.core.domain.library.SavedItem
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.time.Duration.Companion.hours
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
        startAt: String = "2026-09-08T02:00:00.000Z",
        zone: TimeZone = ZONE,
    ): SavedItem.Event = SavedItem.Event(
        id = id,
        title = title,
        startAt = Instant.parse(startAt),
        // One hour long, like the fixed event this fixture had before it took a start.
        endAt = Instant.parse(startAt) + 1.hours,
        timeZone = zone,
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

    fun place(
        id: String,
        name: String? = "Place $id",
        address: String? = "12 Hang Bac, Hanoi",
        note: String? = null,
        createdAt: String = "2026-09-05T00:00:00.000Z",
    ): SavedItem.Place = SavedItem.Place(
        id = id,
        name = name,
        address = address,
        note = note,
        createdAt = Instant.parse(createdAt),
    )

    /** Invented values. The phone number is not real, and the domain is example.com. */
    fun contact(
        id: String,
        name: String = "Contact $id",
        company: String? = "Northwind Studio",
        jobTitle: String? = null,
        phones: List<String> = listOf("+84 90 555 0101"),
        emails: List<String> = listOf("anna@example.com"),
        createdAt: String = "2026-09-06T00:00:00.000Z",
    ): SavedItem.Contact = SavedItem.Contact(
        id = id,
        name = name,
        company = company,
        jobTitle = jobTitle,
        phones = phones,
        emails = emails,
        createdAt = Instant.parse(createdAt),
    )

    fun task(
        id: String,
        title: String = "Task $id",
        dueDate: LocalDate? = LocalDate(2026, 9, 11),
        dueTime: LocalTime? = LocalTime(17, 0),
        note: String? = null,
        calendarEventId: String? = null,
        createdAt: String = "2026-09-07T00:00:00.000Z",
        zone: TimeZone = ZONE,
    ): SavedItem.Task = SavedItem.Task(
        id = id,
        title = title,
        dueDate = dueDate,
        dueTime = dueTime,
        timeZone = zone,
        note = note,
        createdAt = Instant.parse(createdAt),
        calendarEventId = calendarEventId,
    )

    fun reminder(
        id: String,
        title: String = "Reminder $id",
        date: LocalDate = LocalDate(2026, 9, 8),
        time: LocalTime = LocalTime(18, 0),
        note: String? = null,
        calendarEventId: String? = null,
        createdAt: String = "2026-09-07T01:00:00.000Z",
        zone: TimeZone = ZONE,
    ): SavedItem.Reminder = SavedItem.Reminder(
        id = id,
        title = title,
        date = date,
        time = time,
        timeZone = zone,
        note = note,
        createdAt = Instant.parse(createdAt),
        calendarEventId = calendarEventId,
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

    /** Invented values. The domain is example.com. */
    fun note(
        id: String,
        title: String? = "Note $id",
        text: String? = "½ cup oats\n½ cup milk",
        links: List<String> = listOf("https://example.com/overnight-oats"),
        createdAt: String = "2026-09-08T00:00:00.000Z",
    ): SavedItem.Note = SavedItem.Note(
        id = id,
        title = title,
        text = text,
        links = links,
        createdAt = Instant.parse(createdAt),
    )

    fun noteDto(id: String, title: String? = "Note $id", createdAt: String = "2026-09-08T00:00:00.000Z"): NoteItemDto =
        NoteItemDto(
            id = id,
            title = title,
            text = "½ cup oats\n½ cup milk",
            links = listOf("https://example.com/overnight-oats"),
            createdAt = createdAt,
            screenshot = null,
        )

    fun placeDto(
        id: String,
        name: String? = "Place $id",
        createdAt: String = "2026-09-05T00:00:00.000Z",
    ): PlaceItemDto = PlaceItemDto(
        id = id,
        name = name,
        address = "12 Hang Bac, Hanoi",
        note = null,
        createdAt = createdAt,
        screenshot = null,
    )

    fun contactDto(
        id: String,
        name: String = "Contact $id",
        createdAt: String = "2026-09-06T00:00:00.000Z",
    ): ContactItemDto = ContactItemDto(
        id = id,
        name = name,
        company = "Northwind Studio",
        jobTitle = null,
        phones = listOf("+84 90 555 0101"),
        emails = emptyList(),
        createdAt = createdAt,
        screenshot = null,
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

    fun envelope(dto: PlaceItemDto): SavedItemEnvelopeDto = SavedItemEnvelopeDto(
        kind = "place",
        item = JSON.encodeToJsonElement(PlaceItemDto.serializer(), dto).jsonObject,
    )

    fun envelope(dto: ContactItemDto): SavedItemEnvelopeDto = SavedItemEnvelopeDto(
        kind = "contact",
        item = JSON.encodeToJsonElement(ContactItemDto.serializer(), dto).jsonObject,
    )

    fun envelope(dto: TaskItemDto): SavedItemEnvelopeDto = SavedItemEnvelopeDto(
        kind = "task",
        item = JSON.encodeToJsonElement(TaskItemDto.serializer(), dto).jsonObject,
    )

    fun envelope(dto: ReminderItemDto): SavedItemEnvelopeDto = SavedItemEnvelopeDto(
        kind = "reminder",
        item = JSON.encodeToJsonElement(ReminderItemDto.serializer(), dto).jsonObject,
    )

    fun envelope(dto: NoteItemDto): SavedItemEnvelopeDto = SavedItemEnvelopeDto(
        kind = "note",
        item = JSON.encodeToJsonElement(NoteItemDto.serializer(), dto).jsonObject,
    )

    /** The same instance the app decodes responses with. */
    val JSON: Json = NetworkModule.providesJson()
}
