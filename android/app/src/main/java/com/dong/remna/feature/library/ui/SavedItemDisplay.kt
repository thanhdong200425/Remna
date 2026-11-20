@file:OptIn(ExperimentalTime::class)

package com.dong.remna.feature.library.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.dong.remna.R
import com.dong.remna.core.common.CalendarLabels
import com.dong.remna.core.common.LibraryFilter
import com.dong.remna.core.common.LibraryGroupLabel
import com.dong.remna.core.domain.library.SavedItem
import kotlin.time.ExperimentalTime

/**
 * What a saved item reads as in a list row. Port of `expo/src/lib/saved-item-display.ts`.
 *
 * `savedItemHref` has no counterpart: navigation is a callback here, and `RemnaNavDisplay` builds
 * the destination from the item's kind and id.
 */
fun savedItemTitle(item: SavedItem): String = when (item) {
    is SavedItem.Event -> item.title

    is SavedItem.Word -> item.term

    // A place always has one of the two. The address is the title of a place with no name.
    is SavedItem.Place -> item.name ?: item.address.orEmpty()

    is SavedItem.Contact -> item.name

    is SavedItem.Task -> item.title

    is SavedItem.Reminder -> item.title

    // A note always has a text or a link. With no title, the first line of the text is the title.
    is SavedItem.Note -> item.title ?: item.text?.firstLine() ?: item.links.firstOrNull().orEmpty()
}

/**
 * An event reads as when it starts, **in its own timezone**; a word reads as its part of speech and
 * definition. Not a composable, because a list row has no other reason to recompose on locale.
 *
 * [partOfSpeechLabel] turns the stored English part of speech into the app language
 * (`partOfSpeechLabels()`).
 */
fun savedItemSubtitle(item: SavedItem, partOfSpeechLabel: (String) -> String = { it }): String = when (item) {
    is SavedItem.Event -> CalendarLabels.instantMedium(item.startAt, item.timeZone)

    is SavedItem.Word -> listOfNotNull(item.partOfSpeech?.let(partOfSpeechLabel), item.definition).joinToString(" · ")

    // The address, when it is not the title already. Else the note.
    is SavedItem.Place -> (if (item.name != null) item.address else null) ?: item.note.orEmpty()

    // The company, or the first way to reach the person. A contact always has a phone or an email.
    is SavedItem.Contact -> item.company ?: item.phones.firstOrNull() ?: item.emails.firstOrNull().orEmpty()

    // When it is due, in its own zone like an event. A task with no due date shows its note.
    is SavedItem.Task -> item.dueLabel() ?: item.note.orEmpty()

    is SavedItem.Reminder -> CalendarLabels.localDateTime(item.date, item.time)

    // The next thing the note has after its title: the first line of the text, or a link. With
    // no title, the title is that first line, or the first link, so it is not shown again.
    is SavedItem.Note -> when {
        item.title != null -> item.text?.firstLine() ?: item.links.firstOrNull()
        item.text != null -> item.links.firstOrNull()
        else -> item.links.getOrNull(1)
    }.orEmpty()
}

/** The first line with something in it. A row of a list shows one line. */
private fun String.firstLine(): String? = lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }

/** "Sep 11, 2026, 5:00 PM", or the date alone for a task with no due time. Null with no due date. */
fun SavedItem.Task.dueLabel(): String? {
    val date = dueDate ?: return null
    val time = dueTime ?: return CalendarLabels.localDate(date)
    return CalendarLabels.localDateTime(date, time)
}

@Composable
fun libraryGroupLabel(label: LibraryGroupLabel): String = when (label) {
    LibraryGroupLabel.ThisWeek -> stringResource(R.string.library_group_this_week)
    LibraryGroupLabel.Earlier -> stringResource(R.string.library_group_earlier)
}

/**
 * The word of a filter. A chip of the library and a tile of Home show the same one.
 *
 * One branch per filter and no `else`: a new filter does not compile until it has its word.
 */
@StringRes
fun LibraryFilter.labelRes(): Int = when (this) {
    LibraryFilter.All -> R.string.library_filter_all
    LibraryFilter.Calendar -> R.string.library_filter_events
    LibraryFilter.Vocabulary -> R.string.library_filter_words
    LibraryFilter.Place -> R.string.library_filter_places
    LibraryFilter.Contact -> R.string.library_filter_contacts
    LibraryFilter.Task -> R.string.library_filter_tasks
    LibraryFilter.Reminder -> R.string.library_filter_reminders
    LibraryFilter.Note -> R.string.library_filter_notes
}
