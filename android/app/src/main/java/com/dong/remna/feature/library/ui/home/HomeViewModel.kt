package com.dong.remna.feature.library.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.domain.analysis.AnalysisFlowRepository
import com.dong.remna.core.domain.analysis.ResumePoint
import com.dong.remna.core.domain.analysis.resumePointOf
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * One flat state class per screen, as `android/CLAUDE.md` requires: flat rather than
 * `Loading | Success | Error`, so a refresh with data already on screen is representable.
 *
 * Recent items arrive with M3, when there is a repository to read them from.
 */
data class HomeUiState(val resumePoint: ResumePoint = ResumePoint.None) {
    val canResumeDraft: Boolean get() = resumePoint != ResumePoint.None
}

/**
 * Home's state, which until M3 is the answer to one question: is there a screenshot part-way
 * through being turned into something, and how far did it get?
 *
 * The Expo app answers it from `AnalysisFlowProvider`, a React context; here the same state is a
 * `@Singleton` repository, because Home, intake and the draft screen all need it and a composition
 * local cannot outlive the composition (PLAN.md → "Package layout").
 *
 * How far it got matters, not just whether it exists: Resume opens the draft form for a calendar
 * analysis, word choice for a vocabulary one that has no word yet, and Preview when nothing has
 * been analyzed (PLAN.md → "Restore on launch"). The flow is *restored*, not replayed — nothing
 * navigates on its own at launch, exactly as in the Expo app, where the user taps Resume.
 */
@HiltViewModel
class HomeViewModel
@Inject
constructor(repository: AnalysisFlowRepository) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = repository.flow
        .map { flow -> HomeUiState(resumePoint = resumePointOf(flow)) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            // The screen must tolerate an empty first frame: the DataStore read is asynchronous and
            // Home is the first thing composed on a cold start.
            initialValue = HomeUiState(),
        )

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
