@file:OptIn(ExperimentalTime::class)

package com.dong.remna.feature.library.ui

import com.dong.remna.core.domain.library.SavedItem
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** Saved items for `@Preview` only, so each preview stays one line. */
internal object SavedItemPreviews {

    val event = SavedItem.Event(
        id = "event-1",
        title = "Team planning",
        startAt = Instant.parse("2026-09-08T02:00:00.000Z"),
        endAt = Instant.parse("2026-09-08T03:00:00.000Z"),
        timeZone = TimeZone.of("Asia/Ho_Chi_Minh"),
        location = "Meeting room 2",
        notes = "Bring the roadmap deck.",
        reminderMinutesBeforeStart = 30,
        androidCalendarId = "1",
        androidEventId = "77",
        createdAt = Instant.parse("2026-09-04T00:00:00.000Z"),
    )

    val word = SavedItem.Word(
        id = "word-1",
        term = "ubiquitous",
        definition = "Present everywhere at once.",
        partOfSpeech = "adjective",
        pronunciation = "/juːˈbɪkwɪtəs/",
        example = "Screens are ubiquitous in modern offices.",
        sourceSentence = "Screens are ubiquitous in modern offices, and that is the problem.",
        createdAt = Instant.parse("2026-09-03T00:00:00.000Z"),
    )

    val place = SavedItem.Place(
        id = "place-1",
        name = "Cafe Lumen",
        address = "12 Hang Bac, Hoan Kiem, Hanoi",
        note = "The best egg coffee in the Old Quarter.",
        createdAt = Instant.parse("2026-09-05T00:00:00.000Z"),
    )

    // Invented values. The phone numbers are not real, and the domain is example.com.
    val contact = SavedItem.Contact(
        id = "contact-1",
        name = "Anna Tran",
        company = "Northwind Studio",
        jobTitle = "Product designer",
        phones = listOf("+84 90 555 0101", "+84 24 555 0102"),
        emails = listOf("anna@example.com"),
        createdAt = Instant.parse("2026-09-06T00:00:00.000Z"),
    )

    val task = SavedItem.Task(
        id = "task-1",
        title = "Send the sales report",
        dueDate = LocalDate(2026, 9, 11),
        dueTime = LocalTime(17, 0),
        timeZone = TimeZone.of("Asia/Ho_Chi_Minh"),
        note = "Ask Lan for the numbers first.",
        createdAt = Instant.parse("2026-09-07T00:00:00.000Z"),
    )

    val reminder = SavedItem.Reminder(
        id = "reminder-1",
        title = "Call mom",
        date = LocalDate(2026, 9, 8),
        time = LocalTime(18, 0),
        timeZone = TimeZone.of("Asia/Ho_Chi_Minh"),
        note = null,
        createdAt = Instant.parse("2026-09-07T01:00:00.000Z"),
        calendarEventId = "88",
    )

    // Invented values. The domain is example.com.
    val note = SavedItem.Note(
        id = "note-1",
        title = "Overnight oats",
        text = "½ cup rolled oats\n½ cup milk\n1 tbsp chia seeds\nMix, then chill overnight.",
        links = listOf("https://example.com/overnight-oats"),
        createdAt = Instant.parse("2026-09-08T00:00:00.000Z"),
    )

    val items: List<SavedItem> = listOf(event, word)
}
