package com.dong.remna.feature.intake.ui.preview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.analysis.AnalysisFlowRepository
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.analysis.AnalyzeOutcome
import com.dong.remna.core.domain.analysis.SampleKind
import com.dong.remna.core.domain.analysis.isNothingToExtract
import com.dong.remna.core.domain.analysis.isScanLimitReached
import com.dong.remna.core.domain.usage.ScanUsage
import com.dong.remna.core.domain.usage.UsageRepository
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
 * One flat state class, as `android/CLAUDE.md` requires — a screenshot stays on screen while the
 * analysis runs, and `Loading | Success | Error` cannot represent that.
 *
 * [nothingFound] and [error] are separate fields because they are different endings, not two
 * severities of one. A failure offers Retry; "nothing in this screenshot" offers another
 * screenshot, because the backend has already deleted the upload and the same bytes can only
 * produce the same answer.
 */
data class PreviewUiState(
    val screenshotUri: String? = null,
    val analyzing: Boolean = false,
    val error: DomainError? = null,
    val nothingFound: DomainError? = null,
    /** Set for an onboarding sample: the screen then shows the demo header. */
    val sample: SampleKind? = null,
    /**
     * The scans of this week, or null before the first load. The "nothing found" ending shows how
     * many are left, because the server gave the scan back and the user should know that.
     */
    val scanUsage: ScanUsage? = null,
)

/** Where Preview can send the user next. Every one of these replaces Preview rather than stacking. */
sealed interface PreviewEvent {
    /** A draft is ready. The host opens the first screen of that kind. */
    data class OpenDraft(val kind: AnalysisKind) : PreviewEvent

    data class OpenSavedItem(val kind: AnalysisKind, val itemId: String) : PreviewEvent

    data object GoHome : PreviewEvent

    /**
     * An onboarding sample that this account saved before, for example before a reinstall. There
     * is no draft to review, so the demo goes on to the share guide.
     */
    data class SampleAlreadySaved(val kind: AnalysisKind) : PreviewEvent

    /**
     * The user has no scan left this week. Preview stays, and the host shows the limit sheet over
     * it. Not an error on the screen: Retry would get the same answer.
     */
    data object ScanLimitReached : PreviewEvent
}

@HiltViewModel
class PreviewViewModel
@Inject
constructor(private val repository: AnalysisFlowRepository, usage: UsageRepository) :
    ViewModel() {

    private val _uiState = MutableStateFlow(PreviewUiState())

    /** Empty on the first frame: the DataStore read is asynchronous and Preview composes at once. */
    val uiState: StateFlow<PreviewUiState> = _uiState.asStateFlow()

    init {
        // A plain collector, not `stateIn(WhileSubscribed)`. Home can derive its whole state from
        // the repository and stop when nothing is watching; this screen also owns state of its own
        // — an analysis in flight, the message from the last attempt — and that must be true
        // whether or not anyone is currently collecting.
        viewModelScope.launch {
            repository.flow.collect { flow ->
                _uiState.update { it.copy(screenshotUri = flow.pendingScreenshot?.uri, sample = flow.sample) }
            }
        }
        // `analyze()` loads the usage again after every answer of the server, before it returns.
        // So the numbers are new when the "nothing found" ending shows.
        viewModelScope.launch {
            usage.usage.collect { scanUsage -> _uiState.update { it.copy(scanUsage = scanUsage) } }
        }
    }

    private val _events = Channel<PreviewEvent>(capacity = Channel.BUFFERED)
    val events: Flow<PreviewEvent> = _events.receiveAsFlow()

    fun analyze() {
        if (_uiState.value.analyzing) return
        // Read before the request. An existing item empties the flow, and the sample goes with it.
        val isSample = _uiState.value.sample != null
        _uiState.update { it.copy(analyzing = true, error = null, nothingFound = null) }
        viewModelScope.launch {
            when (val result = repository.analyze()) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(analyzing = false) }
                    _events.send(result.data.toEvent(isSample))
                }

                is AppResult.Failure -> when {
                    result.error.isScanLimitReached -> {
                        _uiState.update { it.copy(analyzing = false) }
                        _events.send(PreviewEvent.ScanLimitReached)
                    }

                    result.error.isNothingToExtract ->
                        _uiState.update { it.copy(analyzing = false, nothingFound = result.error) }

                    else -> _uiState.update { it.copy(analyzing = false, error = result.error) }
                }
            }
        }
    }

    /** Cancel, or the close chip: throw the flow away and go home whether or not the server agreed. */
    fun cancel() {
        viewModelScope.launch {
            repository.reject()
            _events.send(PreviewEvent.GoHome)
        }
    }

    private fun AnalyzeOutcome.toEvent(isSample: Boolean): PreviewEvent = when (this) {
        is AnalyzeOutcome.Draft -> PreviewEvent.OpenDraft(analysis.kind)

        is AnalyzeOutcome.ExistingItem -> if (isSample) {
            PreviewEvent.SampleAlreadySaved(kind)
        } else {
            PreviewEvent.OpenSavedItem(kind = kind, itemId = itemId)
        }
    }
}
