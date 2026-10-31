package com.dong.remna.feature.intake.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.analysis.AnalysisFlowRepository
import com.dong.remna.core.domain.analysis.ScreenshotSource
import com.dong.remna.core.domain.analytics.AnalyticsEvent
import com.dong.remna.core.domain.analytics.AnalyticsTracker
import com.dong.remna.core.domain.analytics.track
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * A screenshot that would replace work already in progress, held while the user decides.
 *
 * [wouldDeleteCalendarEvent] is what changes the dialog's words: with a pending finalization there
 * is a real event in the user's calendar that starting over will delete, and the dialog has to say
 * so (`android/CLAUDE.md` → "The analysis flow is the critical state").
 */
data class ReplaceRequest(val source: ScreenshotSource, val wouldDeleteCalendarEvent: Boolean)

data class IntakeUiState(
    val replaceRequest: ReplaceRequest? = null,
    val error: DomainError? = null,
    val staging: Boolean = false,
)

/** The only thing intake asks navigation for. */
sealed interface IntakeEvent {
    data object OpenPreview : IntakeEvent
}

/**
 * Everything between "a screenshot arrived" and "Preview is on screen".
 *
 * It is one ViewModel for both entry paths on purpose: a Share Sheet intent and a Photo Picker
 * result differ only in where the `content://` came from, and giving them separate owners would
 * mean writing the replace confirmation twice. It is hosted at the navigation root rather than on a
 * screen because a share can arrive while any screen is showing.
 */
@HiltViewModel
class IntakeViewModel
@Inject
constructor(
    private val repository: AnalysisFlowRepository,
    private val analytics: AnalyticsTracker = AnalyticsTracker.None,
) : ViewModel() {

    private val _uiState = MutableStateFlow(IntakeUiState())
    val uiState: StateFlow<IntakeUiState> = _uiState.asStateFlow()

    // Buffered rather than conflated: two screenshots shared in quick succession are two separate
    // requests to open Preview, and dropping one would leave the second staged with nothing showing.
    private val _events = Channel<IntakeEvent>(capacity = Channel.BUFFERED, onBufferOverflow = BufferOverflow.SUSPEND)
    val events: Flow<IntakeEvent> = _events.receiveAsFlow()

    /**
     * A screenshot was shared or picked.
     *
     * The confirmation is asked for only when there is a **draft** to lose — a server-side analysis,
     * or an Android event awaiting finalization. A staged screenshot that has not been analyzed is
     * not work in progress: the user picked it, they are looking at it, and picking another one is
     * the ordinary way to change their mind. Prompting there would turn every "Try another" into a
     * dialog about nothing.
     */
    fun onScreenshotChosen(source: ScreenshotSource) = screenshotChosen(source, AnalyticsEvent.Source.Picker)

    fun onScreenshotShared(source: ScreenshotSource) = screenshotChosen(source, AnalyticsEvent.Source.Share)

    private fun screenshotChosen(source: ScreenshotSource, origin: AnalyticsEvent.Source) {
        analytics.track(AnalyticsEvent.screenshot(if (source.sample != null) AnalyticsEvent.Source.Sample else origin))
        viewModelScope.launch {
            val current = repository.flow.first()
            val hasDraft = current.analysis != null || current.pendingFinalization != null
            if (hasDraft) {
                _uiState.update {
                    it.copy(
                        replaceRequest = ReplaceRequest(
                            source = source,
                            wouldDeleteCalendarEvent = current.pendingFinalization != null,
                        ),
                    )
                }
            } else {
                stage(source)
            }
        }
    }

    fun confirmReplace() {
        val request = _uiState.value.replaceRequest ?: return
        _uiState.update { it.copy(replaceRequest = null) }
        viewModelScope.launch { stage(request.source) }
    }

    fun dismissReplace() = _uiState.update { it.copy(replaceRequest = null) }

    fun dismissError() = _uiState.update { it.copy(error = null) }

    private suspend fun stage(source: ScreenshotSource) {
        _uiState.update { it.copy(staging = true) }
        val result = repository.setPendingScreenshot(source)
        _uiState.update { it.copy(staging = false) }
        when (result) {
            is AppResult.Success -> _events.send(IntakeEvent.OpenPreview)
            is AppResult.Failure -> _uiState.update { it.copy(error = result.error) }
        }
    }
}
