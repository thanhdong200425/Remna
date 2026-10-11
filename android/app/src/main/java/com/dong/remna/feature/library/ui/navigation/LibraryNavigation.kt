package com.dong.remna.feature.library.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.dong.remna.core.domain.analysis.ResumePoint
import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.domain.onboarding.ChecklistStep
import com.dong.remna.feature.library.ui.detail.CalendarItemDetailRoute
import com.dong.remna.feature.library.ui.detail.VocabularyItemDetailRoute
import com.dong.remna.feature.library.ui.home.HomeRoute
import com.dong.remna.feature.library.ui.list.LibraryRoute
import kotlinx.serialization.Serializable

/** `app/index.tsx` — the resume affordance, the picker entry, and the three newest saved items. */
@Serializable
data object Home : NavKey

/**
 * `app/library.tsx` — search, the all / calendar / vocabulary filter, and day grouping.
 *
 * [focusSearch] is Expo's `?focus=search`, which Home's magnifier navigates to. It is part of the
 * key rather than screen state so that returning to this entry keeps whichever one the user opened.
 */
@Serializable
data class Library(val focusSearch: Boolean = false) : NavKey

/** `app/calendar-item/[id].tsx`. */
@Serializable
data class CalendarItemDetail(val id: String) : NavKey

/** `app/vocabulary-item/[id].tsx`. */
@Serializable
data class VocabularyItemDetail(val id: String) : NavKey

/** The destination a saved item opens, whichever list it was tapped in. */
fun SavedItem.destination(): NavKey = when (this) {
    is SavedItem.Event -> CalendarItemDetail(id)
    is SavedItem.Word -> VocabularyItemDetail(id)
}

fun EntryProviderScope<NavKey>.libraryEntries(
    onSearchClick: () -> Unit,
    onLibraryClick: () -> Unit,
    onHomeClick: () -> Unit,
    onProfileClick: () -> Unit,
    onChooseScreenshotClick: () -> Unit,
    onResumeClick: (ResumePoint) -> Unit,
    onItemClick: (SavedItem) -> Unit,
    onBack: () -> Unit,
    onItemDeleted: () -> Unit,
    onChecklistStepClick: (ChecklistStep) -> Unit,
) {
    entry<Home> {
        HomeRoute(
            onSearchClick = onSearchClick,
            onLibraryClick = onLibraryClick,
            onProfileClick = onProfileClick,
            onChooseScreenshotClick = onChooseScreenshotClick,
            onResumeClick = onResumeClick,
            onItemClick = onItemClick,
            onChecklistStepClick = onChecklistStepClick,
        )
    }
    entry<Library> { key ->
        LibraryRoute(
            focusSearch = key.focusSearch,
            onHomeClick = onHomeClick,
            onProfileClick = onProfileClick,
            onChooseScreenshotClick = onChooseScreenshotClick,
            onItemClick = onItemClick,
        )
    }
    entry<CalendarItemDetail> { key ->
        CalendarItemDetailRoute(itemId = key.id, onBack = onBack, onDeleted = onItemDeleted)
    }
    entry<VocabularyItemDetail> { key ->
        VocabularyItemDetailRoute(itemId = key.id, onBack = onBack, onDeleted = onItemDeleted)
    }
}
