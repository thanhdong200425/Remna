@file:OptIn(ExperimentalTime::class)

package com.dong.remna.feature.library.ui

import com.dong.remna.core.domain.library.SavedItem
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

    val items: List<SavedItem> = listOf(event, word)
}
