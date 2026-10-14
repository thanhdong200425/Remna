package com.dong.remna.feature.draft.ui.switchkind

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.analysis.AnalysisFlowRepository
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.analysis.isAnalysisGone
import com.dong.remna.core.domain.analysis.isKindNotFound
import com.dong.remna.core.domain.analysis.isScanLimitReached
import dagger.hilt.android.lifecycle.HiltViewModel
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
 * One flat state class, as on Preview: the screenshot stays on screen while the model reads it, and
 * after a failure it is still there under the message.
 *
 * [target] is the kind being looked for. It decides the title, and it is null only on the first
 * frame, before the flow has been read.
 */
data class SwitchKindUiState(
    val target: AnalysisKind? = null,
    val screenshotUri: String? = null,
    val switching: Boolean = false,
    val error: DomainError? = null,
    val showDiscardDialog: Boolean = false,
)

/** Every way the switch screen ends. Each one replaces this screen; none stacks on it. */
sealed interface SwitchKindEvent {
    /** The draft is on [kind] now. Open its first screen. */
    data class Switched(val kind: AnalysisKind) : SwitchKindEvent

    /** The screenshot holds nothing of [asked]. The draft is still on [backTo], untouched. */
    data class NothingFound(val asked: AnalysisKind, val backTo: AnalysisKind) : SwitchKindEvent

    /**
     * The user has no scan left this week. The draft is still on [backTo], untouched. The host
     * opens that draft again and shows the limit sheet over it.
     */
    data class ScanLimitReached(val backTo: AnalysisKind) : SwitchKindEvent

    /** The server no longer has this draft, so the flow was cleared. The user is told why. */
    data object Expired : SwitchKindEvent

    /** Discarded, or there was nothing here to switch. Home, quietly. */
    data object Left : SwitchKindEvent
}

/**
 * Sends the switch the flow says is pending, and reports how it ended.
 *
 * The kind is not an argument. [AnalysisFlowRepository.requestKindSwitch] wrote it into the flow
 * before this screen opened, and that is what lets one screen serve both ways in: a switch the user
 * asked for a moment ago, and one resumed from Home after the app was closed mid-request. Sending it
 * again is safe — the server answers a repeated switch without a second model call.
 */
@HiltViewModel
class SwitchKindViewModel
@Inject
constructor(private val repository: AnalysisFlowRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(SwitchKindUiState())
    val uiState: StateFlow<SwitchKindUiState> = _uiState.asStateFlow()

    private val _events = Channel<SwitchKindEvent>(capacity = Channel.BUFFERED)
    val events: Flow<SwitchKindEvent> = _events.receiveAsFlow()

    /** Where "nothing found" goes back to: the kind the draft was on when this screen opened. */
    private var origin: AnalysisKind? = null

    init {
        viewModelScope.launch {
            // Read once. This screen acts on the flow as it opened; it does not follow later writes,
            // because every later write to it is this screen's own.
            val flow = repository.flow.first()
            val analysis = flow.analysis
            val target = flow.pendingKindSwitch
            when {
                analysis == null -> _events.send(SwitchKindEvent.Left)

                // Nothing is pending, so there is nothing to wait for: show the draft as it is.
                target == null -> _events.send(SwitchKindEvent.Switched(analysis.kind))

                else -> {
                    origin = analysis.kind
                    _uiState.update { it.copy(target = target, screenshotUri = flow.pendingScreenshot?.uri) }
                    switch()
                }
            }
        }
    }

    fun onRetry() {
        if (_uiState.value.switching) return
        viewModelScope.launch { switch() }
    }

    fun onDiscardRequest() = _uiState.update { it.copy(showDiscardDialog = true) }

    fun onDiscardDismiss() = _uiState.update { it.copy(showDiscardDialog = false) }

    fun onDiscardConfirm() {
        _uiState.update { it.copy(showDiscardDialog = false, switching = true, error = null) }
        viewModelScope.launch {
            repository.reject()
            // As on the draft screens: reject clears the flow even when the server call failed.
            _events.send(SwitchKindEvent.Left)
        }
    }

    private suspend fun switch() {
        _uiState.update { it.copy(switching = true, error = null) }
        when (val result = repository.switchKind()) {
            is AppResult.Success -> _events.send(SwitchKindEvent.Switched(result.data.kind))

            is AppResult.Failure -> {
                val asked = _uiState.value.target
                val backTo = origin
                when {
                    result.error.isKindNotFound && asked != null && backTo != null ->
                        _events.send(SwitchKindEvent.NothingFound(asked = asked, backTo = backTo))

                    // No Retry: the same request gets the same answer. The repository has
                    // cleared the pending kind, so the old draft is the one to show.
                    result.error.isScanLimitReached && backTo != null ->
                        _events.send(SwitchKindEvent.ScanLimitReached(backTo = backTo))

                    result.error.isAnalysisGone -> _events.send(SwitchKindEvent.Expired)

                    // Offline, a timeout, a server error. The pending kind is still in the flow, so
                    // Retry sends the same request.
                    else -> _uiState.update { it.copy(switching = false, error = result.error) }
                }
            }
        }
    }
}
