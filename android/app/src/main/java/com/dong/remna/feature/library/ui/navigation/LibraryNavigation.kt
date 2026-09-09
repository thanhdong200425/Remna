package com.dong.remna.feature.library.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.dong.remna.core.domain.analysis.ResumePoint
import com.dong.remna.feature.library.ui.home.HomeRoute
import com.dong.remna.navigation.StubScreen
import kotlinx.serialization.Serializable

/** `app/index.tsx` — the resume affordance, the picker entry, and the three newest saved items. */
@Serializable
data object Home : NavKey

/** `app/library.tsx` — search, the all / calendar / vocabulary filter, and day grouping. */
@Serializable
data object Library : NavKey

/** `app/calendar-item/[id].tsx`. */
@Serializable
data class CalendarItemDetail(val id: String) : NavKey

/** `app/vocabulary-item/[id].tsx`. */
@Serializable
data class VocabularyItemDetail(val id: String) : NavKey

fun EntryProviderScope<NavKey>.libraryEntries(
    onSearchClick: () -> Unit,
    onLibraryClick: () -> Unit,
    onChooseScreenshotClick: () -> Unit,
    onResumeClick: (ResumePoint) -> Unit,
) {
    entry<Home> {
        HomeRoute(
            onSearchClick = onSearchClick,
            onLibraryClick = onLibraryClick,
            onChooseScreenshotClick = onChooseScreenshotClick,
            onResumeClick = onResumeClick,
        )
    }
    entry<Library> { StubScreen(title = "Library", milestone = "M3") }
    entry<CalendarItemDetail> { key -> StubScreen(title = "Event ${key.id}", milestone = "M3") }
    entry<VocabularyItemDetail> { key -> StubScreen(title = "Word ${key.id}", milestone = "M3") }
}
