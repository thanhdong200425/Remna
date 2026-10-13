@file:OptIn(ExperimentalTime::class)

package com.dong.remna.feature.library.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.common.LibraryFilter
import com.dong.remna.core.common.LibraryGroup
import com.dong.remna.core.common.filterSavedItems
import com.dong.remna.core.common.groupSavedItems
import com.dong.remna.core.common.wordsAsTabSeparatedText
import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.domain.library.SavedItemsRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.toKotlinInstant

data class LibraryUiState(
    val query: String = "",
    val filter: LibraryFilter = LibraryFilter.All,
    val groups: List<LibraryGroup> = emptyList(),
    val savedCount: Int = 0,
    /** Every saved word, whatever the filter and the search show. The export takes all of them. */
    val wordCount: Int = 0,
    val loading: Boolean = false,
    val error: DomainError? = null,
) {
    /** Nothing has ever been saved. The illustrated empty state, not a "no match" line. */
    val nothingSaved: Boolean get() = !loading && savedCount == 0

    /** Things are saved, but this filter or this search reaches none of them. */
    val nothingMatched: Boolean get() = !loading && savedCount > 0 && groups.isEmpty()
}

/**
 * [initialFilter] is the chip that is chosen when the screen opens. It comes from the navigation
 * key: a Library tile of Home opens the list on its own kind.
 */
@HiltViewModel(assistedFactory = LibraryViewModel.Factory::class)
class LibraryViewModel
@AssistedInject
constructor(
    private val repository: SavedItemsRepository,
    private val clock: Clock,
    @Assisted initialFilter: LibraryFilter,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(initialFilter: LibraryFilter): LibraryViewModel
    }

    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(initialFilter)

    // Starts true because `init` refreshes immediately: the illustrated "nothing saved yet"
    // empty state must not flash before the first answer arrives.
    private val loading = MutableStateFlow(true)
    private val error = MutableStateFlow<DomainError?>(null)

    val uiState: StateFlow<LibraryUiState> = combine(
        repository.items,
        query,
        filter,
        loading,
        error,
    ) { items, text, kinds, isLoading, problem ->
        LibraryUiState(
            query = text,
            filter = kinds,
            // Grouping runs on every keystroke, as it does in Expo's `useMemo`. The list is the
            // user's own library, so there is nothing here worth a background dispatcher.
            groups = groupSavedItems(filterSavedItems(items, kinds, text), clock.instant().toKotlinInstant()),
            savedCount = items.size,
            wordCount = items.count { it is SavedItem.Word },
            loading = isLoading,
            error = problem,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = LibraryUiState(filter = initialFilter, loading = true),
    )

    init {
        refresh()
    }

    fun onQueryChange(value: String) = query.update { value }

    fun onFilterChange(value: LibraryFilter) = filter.update { value }

    /**
     * Every saved word as tab-separated text, newest first. Built when the user asks for it, and
     * never part of the state: the text can be long, and the list does not need it.
     */
    fun exportText(): String = wordsAsTabSeparatedText(repository.items.value.filterIsInstance<SavedItem.Word>())

    fun refresh() {
        viewModelScope.launch {
            loading.value = true
            error.value = (repository.refresh() as? AppResult.Failure)?.error
            loading.value = false
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
