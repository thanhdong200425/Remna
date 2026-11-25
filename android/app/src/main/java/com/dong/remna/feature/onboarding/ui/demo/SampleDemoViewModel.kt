package com.dong.remna.feature.onboarding.ui.demo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.analysis.SampleKind
import com.dong.remna.core.domain.language.AppLanguageRepository
import com.dong.remna.core.domain.onboarding.OnboardingMilestone
import com.dong.remna.core.domain.onboarding.OnboardingRepository
import com.dong.remna.core.domain.onboarding.SampleScreenshots
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

/**
 * The demo before Sign in. One flat state; the screen reads the step from it:
 *
 * - no [screenshotUri]: the user picks a sample. [preparing] is set while its picture is drawn.
 * - [screenshotUri] and no [result]: Remnas "reads" the screenshot.
 * - [result]: the example result.
 */
data class SampleDemoUiState(
    val preparing: SampleKind? = null,
    val screenshotUri: String? = null,
    val result: SampleDemoResult? = null,
    val error: DomainError? = null,
) {
    val reading: Boolean get() = screenshotUri != null && result == null
}

/**
 * Leaving the demo marks [OnboardingMilestone.SamplePickerDone]. The session gate reads that
 * milestone and opens Sign in, so this ViewModel sends no navigation event.
 *
 * After Sign in, the sample picker of the first run does not show again: the user already saw
 * a sample here.
 */
@HiltViewModel
class SampleDemoViewModel
@Inject
constructor(
    private val samples: SampleScreenshots,
    private val onboarding: OnboardingRepository,
    private val languages: AppLanguageRepository,
    private val clock: Clock,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SampleDemoUiState())
    val uiState: StateFlow<SampleDemoUiState> = _uiState.asStateFlow()

    private var demo: Job? = null

    fun onSampleChosen(kind: SampleKind) {
        if (_uiState.value.preparing != null || _uiState.value.screenshotUri != null) return
        _uiState.update { it.copy(preparing = kind, error = null) }
        demo = viewModelScope.launch {
            when (val picture = samples.create(kind)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(preparing = null, screenshotUri = picture.data.uri) }
                    // The user must see Remnas "read" the picture. A result at once looks like a
                    // still image, not like the app at work.
                    delay(READING_MILLIS)
                    val result = sampleDemoResult(kind, LocalDate.now(clock), languages.current())
                    _uiState.update { it.copy(result = result) }
                    // The user saw a full sample, so the checklist row "Try a sample" is done.
                    onboarding.mark(OnboardingMilestone.SampleTried)
                }

                is AppResult.Failure -> _uiState.update { it.copy(preparing = null, error = picture.error) }
            }
        }
    }

    /** Back on the reading or result step: pick a sample again. */
    fun onBackToSamples() {
        demo?.cancel()
        _uiState.value = SampleDemoUiState()
    }

    /** "Try it with your screenshot": Sign in opens. */
    fun onTryOwnScreenshot() = leave()

    /** Skip: Sign in opens. A skipped demo does not mark SampleTried. */
    fun onSkip() = leave()

    private fun leave() {
        demo?.cancel()
        viewModelScope.launch { onboarding.mark(OnboardingMilestone.SamplePickerDone) }
    }

    internal companion object {
        const val READING_MILLIS = 1_500L
    }
}
