package com.dong.remna.feature.draft.ui.switchkind

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.domain.analysis.AnalysisFlowRepository
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.analysis.KindChoices
import com.dong.remna.core.domain.analysis.kindChoicesOf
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
 * The kind chips at the top of a draft.
 *
 * [visible] is false once the draft has an Android event behind it: from then on the draft is
 * locked, and a switch would leave that event in the calendar with nothing to own it. It is also
 * false for an onboarding sample.
 *
 * [askFor] is the kind the "you will lose your changes" question is open for, or null.
 */
data class KindSwitcherUiState(
    val choices: KindChoices? = null,
    val visible: Boolean = false,
    val askFor: AnalysisKind? = null,
    val showMore: Boolean = false,
)

sealed interface KindSwitcherEvent {
    /** The kind is written down. The switch screen does the rest. */
    data object OpenSwitch : KindSwitcherEvent
}

/**
 * Its own ViewModel rather than a part of `DraftViewModel` and `ChooseWordViewModel`, because both
 * screens show the same chips with the same rules. `IntakeViewModel` and `FlowMaintenanceViewModel`
 * are separate for the same reason: a job that more than one screen needs.
 *
 * It makes no request. Choosing a kind only writes it into the flow
 * ([AnalysisFlowRepository.requestKindSwitch]); the switch screen sends it.
 */
@HiltViewModel
class KindSwitcherViewModel
@Inject
constructor(private val repository: AnalysisFlowRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(KindSwitcherUiState())
    val uiState: StateFlow<KindSwitcherUiState> = _uiState.asStateFlow()

    private val _events = Channel<KindSwitcherEvent>(capacity = Channel.BUFFERED)
    val events: Flow<KindSwitcherEvent> = _events.receiveAsFlow()

    private var draftEdited = false

    /** A second tap while the first one is being written must not open the switch screen twice. */
    private var starting = false

    init {
        viewModelScope.launch {
            repository.flow.collect { flow ->
                draftEdited = flow.draftEdited
                _uiState.update { state ->
                    state.copy(
                        choices = flow.analysis?.let(::kindChoicesOf),
                        // Not in the onboarding demo: its steps are fixed, and a switch would
                        // leave them for a screen the demo header does not know.
                        visible = flow.analysis != null && flow.pendingFinalization == null && !flow.isSample,
                    )
                }
            }
        }
    }

    /** A chip or a row of the "More" sheet. The question comes first when there are edits to lose. */
    fun onKindClick(kind: AnalysisKind) {
        _uiState.update { it.copy(showMore = false) }
        if (draftEdited) {
            _uiState.update { it.copy(askFor = kind) }
        } else {
            start(kind)
        }
    }

    fun onAskConfirm() {
        val kind = _uiState.value.askFor ?: return
        _uiState.update { it.copy(askFor = null) }
        start(kind)
    }

    fun onAskDismiss() = _uiState.update { it.copy(askFor = null) }

    fun onMoreClick() = _uiState.update { it.copy(showMore = true) }

    fun onMoreDismiss() = _uiState.update { it.copy(showMore = false) }

    private fun start(kind: AnalysisKind) {
        if (starting) return
        starting = true
        viewModelScope.launch {
            when (repository.requestKindSwitch(kind)) {
                is AppResult.Success -> _events.send(KindSwitcherEvent.OpenSwitch)

                // Nothing was written, so nothing changed: the chips stay as they are.
                is AppResult.Failure -> starting = false
            }
        }
    }
}
