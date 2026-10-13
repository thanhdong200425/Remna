package com.dong.remna.feature.library.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.dong.remna.core.common.LibraryFilter
import com.dong.remna.core.designsystem.components.RemnaNavTab
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.analysis.ResumePoint
import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.domain.onboarding.ChecklistStep
import com.dong.remna.feature.library.ui.detail.CalendarItemDetailRoute
import com.dong.remna.feature.library.ui.detail.ContactItemDetailRoute
import com.dong.remna.feature.library.ui.detail.NoteItemDetailRoute
import com.dong.remna.feature.library.ui.detail.PlaceItemDetailRoute
import com.dong.remna.feature.library.ui.detail.ReminderItemDetailRoute
import com.dong.remna.feature.library.ui.detail.TaskItemDetailRoute
import com.dong.remna.feature.library.ui.detail.VocabularyItemDetailRoute
import com.dong.remna.feature.library.ui.home.HomeRoute
import com.dong.remna.feature.library.ui.list.LibraryRoute
import kotlinx.serialization.Serializable

/**
 * `app/index.tsx` — the screenshot card with the resume affordance, "Up next" or the newest saved
 * items, and the Library tiles. Not a port of the Expo screen any more since 2026-10-13: see
 * "Home" in `android/PLAN.md`.
 */
@Serializable
data object Home : NavKey

/**
 * `app/library.tsx` — search, the all / calendar / vocabulary filter, and day grouping.
 *
 * [focusSearch] is Expo's `?focus=search`, which Home's magnifier navigates to. It is part of the
 * key rather than screen state so that returning to this entry keeps whichever one the user opened.
 *
 * [filter] is the chip that is chosen when the list opens. A Library tile of Home sets it. The
 * nav bar opens the list on [LibraryFilter.All].
 */
@Serializable
data class Library(val focusSearch: Boolean = false, val filter: LibraryFilter = LibraryFilter.All) : NavKey

/** `app/calendar-item/[id].tsx`. */
@Serializable
data class CalendarItemDetail(val id: String) : NavKey

/** `app/vocabulary-item/[id].tsx`. */
@Serializable
data class VocabularyItemDetail(val id: String) : NavKey

/** The screen of a saved place. New in step 3. */
@Serializable
data class PlaceItemDetail(val id: String) : NavKey

/** The screen of a saved contact. New in step 3. */
@Serializable
data class ContactItemDetail(val id: String) : NavKey

/** The screen of a saved task. New in step 4. */
@Serializable
data class TaskItemDetail(val id: String) : NavKey

/** The screen of a saved reminder. New in step 4. */
@Serializable
data class ReminderItemDetail(val id: String) : NavKey

/** The screen of a saved note. New in step 5. */
@Serializable
data class NoteItemDetail(val id: String) : NavKey

/** The destination a saved item opens, whichever list it was tapped in. */
fun SavedItem.destination(): NavKey = savedItemDestination(kind, id)

/**
 * The screen of the saved item with this kind and id. The one map from a kind to its item screen:
 * a tap in a list, a Save and an "already saved" answer all use it.
 */
fun savedItemDestination(kind: AnalysisKind, id: String): NavKey = when (kind) {
    AnalysisKind.Calendar -> CalendarItemDetail(id)
    AnalysisKind.Vocabulary -> VocabularyItemDetail(id)
    AnalysisKind.Place -> PlaceItemDetail(id)
    AnalysisKind.Contact -> ContactItemDetail(id)
    AnalysisKind.Task -> TaskItemDetail(id)
    AnalysisKind.Reminder -> ReminderItemDetail(id)
    AnalysisKind.Note -> NoteItemDetail(id)
}

fun EntryProviderScope<NavKey>.libraryEntries(
    onSearchClick: () -> Unit,
    onTabClick: (RemnaNavTab) -> Unit,
    onChooseScreenshotClick: () -> Unit,
    onResumeClick: (ResumePoint) -> Unit,
    onItemClick: (SavedItem) -> Unit,
    onFilterClick: (LibraryFilter) -> Unit,
    onBack: () -> Unit,
    onItemDeleted: () -> Unit,
    onChecklistStepClick: (ChecklistStep) -> Unit,
) {
    entry<Home> {
        HomeRoute(
            onSearchClick = onSearchClick,
            onTabClick = onTabClick,
            onChooseScreenshotClick = onChooseScreenshotClick,
            onResumeClick = onResumeClick,
            onItemClick = onItemClick,
            onFilterClick = onFilterClick,
            onChecklistStepClick = onChecklistStepClick,
        )
    }
    entry<Library> { key ->
        LibraryRoute(
            focusSearch = key.focusSearch,
            initialFilter = key.filter,
            onTabClick = onTabClick,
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
    entry<PlaceItemDetail> { key ->
        PlaceItemDetailRoute(itemId = key.id, onBack = onBack, onDeleted = onItemDeleted)
    }
    entry<ContactItemDetail> { key ->
        ContactItemDetailRoute(itemId = key.id, onBack = onBack, onDeleted = onItemDeleted)
    }
    entry<TaskItemDetail> { key ->
        TaskItemDetailRoute(itemId = key.id, onBack = onBack, onDeleted = onItemDeleted)
    }
    entry<ReminderItemDetail> { key ->
        ReminderItemDetailRoute(itemId = key.id, onBack = onBack, onDeleted = onItemDeleted)
    }
    entry<NoteItemDetail> { key ->
        NoteItemDetailRoute(itemId = key.id, onBack = onBack, onDeleted = onItemDeleted)
    }
}
