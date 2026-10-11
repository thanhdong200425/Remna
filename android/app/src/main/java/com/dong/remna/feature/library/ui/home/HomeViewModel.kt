package com.dong.remna.feature.library.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.analysis.AnalysisFlowRepository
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
import javax.inject.Inject

/**
 * One flat state class per screen, as `android/CLAUDE.md` requires: flat rather than
 * `Loading | Success | Error`, so a refresh with data already on screen is representable.
 */
data class HomeUiState(
    val resumePoint: ResumePoint = ResumePoint.None,
    val recent: List<SavedItem> = emptyList(),
    val loading: Boolean = false,
    val error: DomainError? = null,
    /** The onboarding checklist, or null once it is hidden or finished. */
    val checklist: Set<ChecklistStep>? = null,
) {
    val canResumeDraft: Boolean get() = resumePoint != ResumePoint.None

    /** Expo's `items.slice(0, 3)`. The empty card shows only once a load has actually finished. */
    val showEmptyCard: Boolean get() = !loading && recent.isEmpty()
}

@HiltViewModel
class HomeViewModel
@Inject
constructor(
    flowRepository: AnalysisFlowRepository,
    private val savedItems: SavedItemsRepository,
    private val onboarding: OnboardingRepository,
) : ViewModel() {

    // Starts true because `init` refreshes immediately. A first frame with `loading = false` and an
    // empty list would flash "nothing saved yet" at someone who has saved plenty.
    private val loading = MutableStateFlow(true)
    private val error = MutableStateFlow<DomainError?>(null)

    val uiState: StateFlow<HomeUiState> = combine(
        flowRepository.flow,
        savedItems.items,
        loading,
        error,
        onboarding.progress,
    ) { flow, items, isLoading, problem, progress ->
        HomeUiState(
            resumePoint = resumePointOf(flow),
            recent = items.take(RECENT_COUNT),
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
        const val RECENT_COUNT = 3
    }
}
