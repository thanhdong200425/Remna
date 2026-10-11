package com.dong.remna.feature.onboarding.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.domain.onboarding.OnboardingMilestone
import com.dong.remna.core.domain.onboarding.OnboardingProgress
import com.dong.remna.core.domain.onboarding.OnboardingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Onboarding progress for the two roots of the app: the session gate and the signed-in back stack.
 *
 * Hosted at the root like `IntakeViewModel`, because the milestones are reached from many screens.
 * A share can arrive on any of them. The roots also decide what a start opens on: the intro before
 * Sign in, and the sample picker after the first sign-in.
 */
@HiltViewModel
class OnboardingViewModel
@Inject
constructor(private val repository: OnboardingRepository) : ViewModel() {

    /**
     * Null until the first read from disk finishes. The roots show nothing until then, so a first
     * launch does not flash Sign in before the intro, or Home before the sample picker.
     */
    val progress: StateFlow<OnboardingProgress?> = repository.progress.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = null,
    )

    /**
     * A failed write is ignored on purpose. The worst result is a checklist row that stays open or
     * an onboarding screen that shows once more, and neither is worth an error message.
     */
    fun mark(milestone: OnboardingMilestone) {
        viewModelScope.launch { repository.mark(milestone) }
    }

    /**
     * A screenshot came in through the Share Sheet.
     *
     * It also closes the sample picker of the first run: a user who already shares to Remnas does
     * not need the demo. The checklist on Home still offers it.
     */
    fun onShareReceived() {
        mark(OnboardingMilestone.SharedFromAnotherApp)
        mark(OnboardingMilestone.SamplePickerDone)
    }
}
