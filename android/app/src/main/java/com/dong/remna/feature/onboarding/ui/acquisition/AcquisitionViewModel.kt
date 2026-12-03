package com.dong.remna.feature.onboarding.ui.acquisition

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.domain.analytics.AnalyticsEvent
import com.dong.remna.core.domain.analytics.AnalyticsTracker
import com.dong.remna.core.domain.analytics.track
import com.dong.remna.core.domain.onboarding.AcquisitionChannel
import com.dong.remna.core.domain.onboarding.AcquisitionNoteStore
import com.dong.remna.core.domain.onboarding.MAX_ACQUISITION_NOTE_CHARS
import com.dong.remna.core.domain.onboarding.OnboardingMilestone
import com.dong.remna.core.domain.onboarding.OnboardingRepository
import com.dong.remna.core.domain.onboarding.cleanAcquisitionNote
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.random.Random

/**
 * @param channels the answers in the order they show. [AcquisitionChannel.Other] is always last.
 * @param otherOpen "Other" was tapped: the text field and Continue show.
 * @param done an answer or Skip was sent. Every later tap does nothing.
 */
data class AcquisitionUiState(
    val channels: List<AcquisitionChannel>,
    val otherOpen: Boolean = false,
    val note: String = "",
    val done: Boolean = false,
)

/**
 * "Where did you hear about Remnas?", between the intro and the demo (vc11, 2026-12-03).
 *
 * Every way out marks [OnboardingMilestone.AcquisitionAsked]. The session gate reads that milestone
 * and opens the demo, so this ViewModel sends no navigation event.
 */
@HiltViewModel
class AcquisitionViewModel
@Inject
constructor(
    private val onboarding: OnboardingRepository,
    private val notes: AcquisitionNoteStore,
    private val analytics: AnalyticsTracker,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AcquisitionUiState(channels = shuffledChannels(Random.Default)))
    val uiState: StateFlow<AcquisitionUiState> = _uiState.asStateFlow()

    /** A tap on an answer. "Other" opens the text field; every other answer ends the screen. */
    fun onChannel(channel: AcquisitionChannel) {
        if (_uiState.value.done) return
        if (channel == AcquisitionChannel.Other) {
            _uiState.update { it.copy(otherOpen = true) }
        } else {
            finish(channel, note = null)
        }
    }

    fun onNoteChanged(text: String) {
        _uiState.update { it.copy(note = text.take(MAX_ACQUISITION_NOTE_CHARS)) }
    }

    /** Continue after "Other". The text is optional. */
    fun onOtherSubmitted() = finish(AcquisitionChannel.Other, note = cleanAcquisitionNote(_uiState.value.note))

    fun onSkip() = finish(channel = null, note = null)

    private fun finish(channel: AcquisitionChannel?, note: String?) {
        if (_uiState.value.done) return
        _uiState.update { it.copy(done = true) }
        // Before the mark: the mark opens the demo, and this ViewModel may be cleared right after.
        analytics.track(AnalyticsEvent.acquisitionAnswer(channel))
        viewModelScope.launch {
            // A failed save loses only the optional text. The user still moves on.
            if (note != null) notes.save(note)
            // A failed mark keeps this screen. Unlock it, or every tap would do nothing and the
            // user would be stuck. A second tap then sends the event again, which is rare and fine.
            if (onboarding.mark(OnboardingMilestone.AcquisitionAsked) !is AppResult.Success) {
                _uiState.update { it.copy(done = false) }
            }
        }
    }
}

/**
 * The answers in a new random order, with "Other" last.
 *
 * Why random: people tend to tap the first answer, so a fixed order would make the first channel
 * look bigger than it is.
 */
internal fun shuffledChannels(random: Random): List<AcquisitionChannel> =
    AcquisitionChannel.entries.filter { it != AcquisitionChannel.Other }.shuffled(random) + AcquisitionChannel.Other
