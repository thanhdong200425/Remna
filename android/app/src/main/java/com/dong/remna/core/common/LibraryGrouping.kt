@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.common

import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.library.SavedItem
import kotlin.time.Duration.Companion.days
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * Which kinds the library list is showing. Port of `LibraryFilter` in
 * `expo/src/lib/library-grouping.ts`, whose ids are `"all" | "calendar" | "vocabulary"`.
 *
 * The chips read All / Events / Words / Places / Contacts / Tasks / Reminders / Notes — those are labels,
 * and they live in the string resources.
 */
enum class LibraryFilter {
    All,
    Calendar,
    Vocabulary,
    Place,
    Contact,
    Task,
    Reminder,
    Note,
}

/**
 * The kind a filter shows, or null for [LibraryFilter.All], which shows every kind.
 *
 * One branch per filter and no `else`: a new filter does not compile until it names its kind.
 */
val LibraryFilter.kind: AnalysisKind?
    get() = when (this) {
        LibraryFilter.All -> null
        LibraryFilter.Calendar -> AnalysisKind.Calendar
        LibraryFilter.Vocabulary -> AnalysisKind.Vocabulary
        LibraryFilter.Place -> AnalysisKind.Place
        LibraryFilter.Contact -> AnalysisKind.Contact
        LibraryFilter.Task -> AnalysisKind.Task
        LibraryFilter.Reminder -> AnalysisKind.Reminder
        LibraryFilter.Note -> AnalysisKind.Note
    }

/**
 * The heading over a group of rows. An enum rather than Expo's literal strings, because the words
 * belong in `strings.xml` like every other piece of copy in this app. The copy itself is unchanged.
 */
enum class LibraryGroupLabel {
    ThisWeek,
    Earlier,
}

data class LibraryGroup(val label: LibraryGroupLabel, val items: List<SavedItem>)

private val WEEK = 7.days

/**
 * Every field a search should reach, joined so matching stays one pass.
 *
 * Note what is **not** here: an event's date. Searching "September" finds nothing, which is Expo's
 * behaviour and not an oversight — the dates on screen are locale-formatted, so matching against
 * them would work in one language and fail in another.
 */
fun searchableText(item: SavedItem): String = when (item) {
    is SavedItem.Event -> listOfNotNull(item.title, item.location, item.notes)

    is SavedItem.Word -> listOfNotNull(
        item.term,
        item.definition,
        item.partOfSpeech,
        item.example,
        item.sourceSentence,
    )

    is SavedItem.Place -> listOfNotNull(item.name, item.address, item.note)

    is SavedItem.Contact -> listOfNotNull(item.name, item.company, item.jobTitle) + item.phones + item.emails

    is SavedItem.Task -> listOfNotNull(item.title, item.note)

    is SavedItem.Reminder -> listOfNotNull(item.title, item.note)

    is SavedItem.Note -> listOfNotNull(item.title, item.text) + item.links
}.joinToString(" ").lowercase()

fun filterSavedItems(items: List<SavedItem>, filter: LibraryFilter, query: String): List<SavedItem> {
    val needle = query.trim().lowercase()
    val wanted = filter.kind
    return items.filter { item ->
        if (wanted != null && item.kind != wanted) return@filter false
        needle.isEmpty() || searchableText(item).contains(needle)
    }
}

/**
 * How many saved items there are of each kind. A kind with no item is not in the map.
 *
 * Home shows these numbers on its Library tiles. Expo has a `countByKind` too, and nothing there
 * calls it.
 */
fun countByKind(items: List<SavedItem>): Map<AnalysisKind, Int> = items.groupingBy { it.kind }.eachCount()

/**
 * Two buckets only: what arrived in the last seven days, and everything else.
 *
 * An empty bucket is dropped, so the list never renders a heading with no rows under it.
 */
fun groupSavedItems(items: List<SavedItem>, now: Instant): List<LibraryGroup> {
    val cutoff = now - WEEK
    val (recent, earlier) = items.partition { it.createdAt >= cutoff }

    return listOf(
        LibraryGroup(LibraryGroupLabel.ThisWeek, recent),
        LibraryGroup(LibraryGroupLabel.Earlier, earlier),
    ).filter { it.items.isNotEmpty() }
}
