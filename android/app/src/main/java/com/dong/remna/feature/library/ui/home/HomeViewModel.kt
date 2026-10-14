@file:OptIn(ExperimentalTime::class)

package com.dong.remna.feature.library.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.common.LibraryFilter
import com.dong.remna.core.common.UpcomingItem
import com.dong.remna.core.common.countByKind
import com.dong.remna.core.common.kind
import com.dong.remna.core.common.upcomingItems
import com.dong.remna.core.domain.analysis.AnalysisFlowRepository
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.analysis.ResumePoint
import com.dong.remna.core.domain.analysis.resumePointOf
import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.domain.library.SavedItemsRepository
import com.dong.remna.core.domain.onboarding.ChecklistStep
import com.dong.remna.core.domain.onboarding.OnboardingMilestone
import com.dong.remna.core.domain.onboarding.OnboardingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject
import kotlin.time.ExperimentalTime
import kotlin.time.toKotlinInstant

/**
 * One flat state class per screen, as `android/CLAUDE.md` requires: flat rather than
 * `Loading | Success | Error`, so a refresh with data already on screen is representable.
 */
data class HomeUiState(
    val resumePoint: ResumePoint = ResumePoint.None,
    /** "Up next": the saved items with a time that is still to come, the soonest first. */
    val upNext: List<UpcomingItem> = emptyList(),
    /** The newest saved items. Home shows them only when [upNext] is empty: see [showRecent]. */
    val recent: List<SavedItem> = emptyList(),
    val savedCount: Int = 0,
    /** How many saved items each kind has. A kind with no item is not in the map. */
    val countByKind: Map<AnalysisKind, Int> = emptyMap(),
    val loading: Boolean = false,
    val error: DomainError? = null,
    /** The onboarding checklist, or null once it is hidden or finished. */
    val checklist: Set<ChecklistStep>? = null,
) {
    val canResumeDraft: Boolean get() = resumePoint != ResumePoint.None

    /**
     * "Recently saved" takes the place of "Up next" when nothing is up next. So a user who saves
     * only words, places or notes still sees rows on Home. With nothing saved, neither one shows.
     */
    val showRecent: Boolean get() = upNext.isEmpty() && recent.isNotEmpty()

    /** The number on a Library tile: every saved item for All, else the items of that kind. */
    fun count(filter: LibraryFilter): Int = filter.kind?.let { countByKind[it] ?: 0 } ?: savedCount
}

@HiltViewModel
class HomeViewModel
@Inject
constructor(
    flowRepository: AnalysisFlowRepository,
    private val savedItems: SavedItemsRepository,
    private val onboarding: OnboardingRepository,
    private val clock: Clock,
) : ViewModel() {

    // Starts true because `init` refreshes immediately, so the refresh indicator shows from the
    // first frame.
    private val loading = MutableStateFlow(true)
    private val error = MutableStateFlow<DomainError?>(null)

    /**
     * The moment "Up next" is counted from. [refresh] sets it each time Home comes back into view,
     * so an event that has started leaves "Up next" then, at the latest. No timer runs.
     *
     * It is a flow of its own, and not a clock read inside `combine`, on purpose. A refresh that
     * changes nothing else would make no new state, and the old rows would stay.
     */
    private val now = MutableStateFlow(clock.instant().toKotlinInstant())

    val uiState: StateFlow<HomeUiState> = combine(
        flowRepository.flow,
        savedItems.items.combine(now) { items, at -> items to at },
        loading,
        error,
        onboarding.progress,
    ) { flow, (items, at), isLoading, problem, progress ->
        HomeUiState(
            resumePoint = resumePointOf(flow),
            upNext = upcomingItems(items, now = at, limit = SECTION_ROWS),
            recent = items.take(SECTION_ROWS),
            savedCount = items.size,
            countByKind = countByKind(items),
            loading = isLoading,
            error = problem,
            checklist = progress.doneSteps.takeIf { progress.showChecklist },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = HomeUiState(loading = true),
    )

    init {
        refresh()
    }

    /**
     * Called again every time Home comes back into view, which is Expo's `useFocusEffect`. Cheap
     * enough to do unconditionally: the list is small and the user has just navigated.
     */
    fun refresh() {
        now.value = clock.instant().toKotlinInstant()
        viewModelScope.launch {
            loading.value = true
            // A failed refresh keeps whatever is already on screen. The cache is untouched by a
            // failure, so the rows stay and the message explains why they may be old.
            error.value = (savedItems.refresh() as? AppResult.Failure)?.error
            loading.value = false
        }
    }

    fun hideChecklist() {
        viewModelScope.launch { onboarding.mark(OnboardingMilestone.ChecklistHidden) }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L

        /** How many rows "Up next" and "Recently saved" show. Expo's `items.slice(0, 3)`. */
        const val SECTION_ROWS = 3
    }
}
