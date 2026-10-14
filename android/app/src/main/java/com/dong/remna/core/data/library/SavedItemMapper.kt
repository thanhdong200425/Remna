@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.data.library

import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.domain.library.ScreenshotAccess
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.Json
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

private const val KIND_CALENDAR = "calendar"
private const val KIND_VOCABULARY = "vocabulary"
private const val KIND_PLACE = "place"
private const val KIND_CONTACT = "contact"
private const val KIND_TASK = "task"
private const val KIND_REMINDER = "reminder"
private const val KIND_NOTE = "note"

/**
 * Wire shapes to domain models.
 *
 * Two jobs beyond copying fields. Timestamps become [Instant] here, so nothing above the data layer
 * ever parses a string — which is also why `LibraryGrouping` has no "unparsable date" branch the
 * way its Expo counterpart does. And the screenshot's relative path becomes an absolute URL, so the
 * UI never has to know where the backend lives.
 *
 * A body that will not parse throws, and `apiCall` turns that into `DomainError.Unknown`. That is
 * the right answer: a saved item with an unreadable `startAt` is a backend contract break, not
 * something to render half of.
 */
class SavedItemMapper(private val baseUrl: String, private val json: Json) {

    /**
     * One envelope of `GET /items`, or null for a kind this version of the app does not know.
     *
     * Null rather than a failure, so that a backend which has gained a kind does not take the whole
     * library down in an app that predates it. A **known** kind whose body does not match still
     * throws, like every other mapping here.
     */
    fun toDomain(envelope: SavedItemEnvelopeDto): SavedItem? = when (envelope.kind) {
        KIND_CALENDAR -> toDomain(json.decodeFromJsonElement(CalendarItemDto.serializer(), envelope.item))
        KIND_VOCABULARY -> toDomain(json.decodeFromJsonElement(VocabularyItemDto.serializer(), envelope.item))
        KIND_PLACE -> toDomain(json.decodeFromJsonElement(PlaceItemDto.serializer(), envelope.item))
        KIND_CONTACT -> toDomain(json.decodeFromJsonElement(ContactItemDto.serializer(), envelope.item))
        KIND_TASK -> toDomain(json.decodeFromJsonElement(TaskItemDto.serializer(), envelope.item))
        KIND_REMINDER -> toDomain(json.decodeFromJsonElement(ReminderItemDto.serializer(), envelope.item))
        KIND_NOTE -> toDomain(json.decodeFromJsonElement(NoteItemDto.serializer(), envelope.item))
        else -> null
    }

    fun toDomain(dto: CalendarItemDto): SavedItem.Event = SavedItem.Event(
        id = dto.id,
        title = dto.title,
        startAt = Instant.parse(dto.startAt),
        endAt = Instant.parse(dto.endAt),
        timeZone = TimeZone.of(dto.timeZone),
        location = dto.location,
        notes = dto.notes,
        reminderMinutesBeforeStart = dto.reminderMinutesBeforeStart,
        androidCalendarId = dto.androidCalendarId,
        androidEventId = dto.androidEventId,
        createdAt = Instant.parse(dto.createdAt),
        screenshot = dto.screenshot?.toDomain(),
    )

    fun toDomain(dto: VocabularyItemDto): SavedItem.Word = SavedItem.Word(
        id = dto.id,
        term = dto.term,
        definition = dto.definition,
        partOfSpeech = dto.partOfSpeech,
        pronunciation = dto.pronunciation,
        example = dto.example,
        sourceSentence = dto.sourceSentence,
        createdAt = Instant.parse(dto.createdAt),
        screenshot = dto.screenshot?.toDomain(),
        ankiNoteId = dto.ankiNoteId,
    )

    fun toDomain(dto: PlaceItemDto): SavedItem.Place = SavedItem.Place(
        id = dto.id,
        name = dto.name,
        address = dto.address,
        note = dto.note,
        createdAt = Instant.parse(dto.createdAt),
        screenshot = dto.screenshot?.toDomain(),
    )

    fun toDomain(dto: NoteItemDto): SavedItem.Note = SavedItem.Note(
        id = dto.id,
        title = dto.title,
        text = dto.text,
        links = dto.links,
        createdAt = Instant.parse(dto.createdAt),
        screenshot = dto.screenshot?.toDomain(),
    )

    fun toDomain(dto: ContactItemDto): SavedItem.Contact = SavedItem.Contact(
        id = dto.id,
        name = dto.name,
        company = dto.company,
        jobTitle = dto.jobTitle,
        phones = dto.phones,
        emails = dto.emails,
        createdAt = Instant.parse(dto.createdAt),
        screenshot = dto.screenshot?.toDomain(),
    )

    fun toDomain(dto: TaskItemDto): SavedItem.Task = SavedItem.Task(
        id = dto.id,
        title = dto.title,
        dueDate = dto.dueDate?.let(LocalDate::parse),
        dueTime = dto.dueTime?.let(LocalTime::parse),
        timeZone = TimeZone.of(dto.timeZone),
        note = dto.note,
        createdAt = Instant.parse(dto.createdAt),
        screenshot = dto.screenshot?.toDomain(),
        calendarEventId = dto.calendarEventId,
    )

    fun toDomain(dto: ReminderItemDto): SavedItem.Reminder = SavedItem.Reminder(
        id = dto.id,
        title = dto.title,
        date = LocalDate.parse(dto.date),
        time = LocalTime.parse(dto.time),
        timeZone = TimeZone.of(dto.timeZone),
        note = dto.note,
        createdAt = Instant.parse(dto.createdAt),
        screenshot = dto.screenshot?.toDomain(),
        calendarEventId = dto.calendarEventId,
    )

    private fun ScreenshotAccessDto.toDomain(): ScreenshotAccess =
        ScreenshotAccess(url = origin() + url, accessToken = accessToken)

    /**
     * `ApiBaseUrl.VALUE` is `http://host:3001/api/` and the server's `screenshot.url` already
     * starts with `/api/`, so the suffix comes off before they are joined. Same trick as
     * `screenshotUrl()` in `expo/src/integrations/remna-api.ts`.
     */
    private fun origin(): String = baseUrl.removeSuffix("/").removeSuffix("/api")
}
