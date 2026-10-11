package com.dong.remna.feature.onboarding.ui.samples

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.analysis.SampleKind
import com.dong.remna.core.domain.analysis.ScreenshotSource
import com.dong.remna.core.domain.onboarding.OnboardingMilestone
import com.dong.remna.core.domain.onboarding.OnboardingRepository
import com.dong.remna.core.domain.onboarding.SampleScreenshots
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * @param preparing the sample being drawn right now. Set while the PNG is written, so a second tap
 *   does not start a second sample.
 */
data class SamplePickerUiState(val preparing: SampleKind? = null, val error: DomainError? = null)

sealed interface SamplePickerEvent {
    /** The sample is drawn. Intake takes it from here, the same way it takes a shared screenshot. */
    data class StartSample(val source: ScreenshotSource) : SamplePickerEvent

    /** Skip, or Back on the first run. */
    data object Skipped : SamplePickerEvent
}

@HiltViewModel
class SamplePickerViewModel
@Inject
constructor(
    private val samples: SampleScreenshots,
    private val onboarding: OnboardingRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SamplePickerUiState())
    val uiState: StateFlow<SamplePickerUiState> = _uiState.asStateFlow()

    private val _events = Channel<SamplePickerEvent>(capacity = Channel.BUFFERED)
    val events: Flow<SamplePickerEvent> = _events.receiveAsFlow()

    fun onSampleChosen(kind: SampleKind) {
        if (_uiState.value.preparing != null) return
        _uiState.update { it.copy(preparing = kind, error = null) }
        viewModelScope.launch {
            when (val result = samples.create(kind)) {
                is AppResult.Success -> {
                    // Choosing a sample closes the picker of the first run for good. If the user
                    // leaves the demo, the checklist on Home still offers the sample again.
                    onboarding.mark(OnboardingMilestone.SamplePickerDone)
                    _uiState.update { it.copy(preparing = null) }
                    _events.send(SamplePickerEvent.StartSample(result.data))
                }

                is AppResult.Failure -> _uiState.update { it.copy(preparing = null, error = result.error) }
            }
        }
    }

    fun onSkip() {
        viewModelScope.launch {
            onboarding.mark(OnboardingMilestone.SamplePickerDone)
            _events.send(SamplePickerEvent.Skipped)
        }
    }
}
