@file:OptIn(ExperimentalTime::class)

package com.dong.remna.feature.library.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.dong.remna.R
import com.dong.remna.core.common.CalendarLabels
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
}

/**
 * An event reads as when it starts, **in its own timezone**; a word reads as its part of speech and
 * definition. Not a composable, because a list row has no other reason to recompose on locale.
 */
fun savedItemSubtitle(item: SavedItem): String = when (item) {
    is SavedItem.Event -> CalendarLabels.instantMedium(item.startAt, item.timeZone)
    is SavedItem.Word -> listOfNotNull(item.partOfSpeech, item.definition).joinToString(" · ")
}

@Composable
fun libraryGroupLabel(label: LibraryGroupLabel): String = when (label) {
    LibraryGroupLabel.ThisWeek -> stringResource(R.string.library_group_this_week)
    LibraryGroupLabel.Earlier -> stringResource(R.string.library_group_earlier)
}
