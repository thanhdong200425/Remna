package com.dong.remna.feature.draft.ui.task

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.common.FieldMessage
import com.dong.remna.core.common.validateTaskCard
import com.dong.remna.core.domain.analysis.AnalysisFlowRepository
import com.dong.remna.core.domain.analysis.DraftAnalysis
import com.dong.remna.core.domain.task.TaskCard
import com.dong.remna.core.domain.task.TaskDraft
import com.dong.remna.core.domain.task.TaskField
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ReviewTaskUiState(
    /** The draft as this screen has it: the chosen task, and the user's edits. */
    val draft: TaskDraft? = null,
    val errors: Map<TaskField, FieldMessage> = emptyMap(),
    val saving: Boolean = false,
    /** Set when the user tapped Save with errors showing, cleared on the next edit. */
    val showInvalidNotice: Boolean = false,
    /** The sheet with every task of the draft is open. */
    val showChoices: Boolean = false,
    val showDiscardDialog: Boolean = false,
    val error: DomainError? = null,
    /** An onboarding sample: the screen shows the demo header, and Save and Discard end the demo. */
    val isSample: Boolean = false,
) {
    /** The task the fields show. */
    val card: TaskCard? get() = draft?.card

    /** "Choose a different task" shows only when the draft has another one. */
    val canChooseAnother: Boolean get() = (draft?.candidates?.size ?: 0) > 1
}

sealed interface ReviewTaskEvent {
    /** Saved. The screen of the saved task opens. */
    data class Saved(val itemId: String) : ReviewTaskEvent

    /** Discarded, or there was nothing here to show. Home, quietly. */
    data object Left : ReviewTaskEvent

    /** An onboarding sample was saved or discarded, when the AI read a sample as a task. */
    data class SampleFinished(val saved: Boolean) : ReviewTaskEvent
}

/**
 * The review screen of a task draft. New in step 4. It works like `ReviewPlaceViewModel`: the
 * chosen task and the edits are inside the draft, and one write stores both.
 */
@HiltViewModel
class ReviewTaskViewModel
@Inject
constructor(private val repository: AnalysisFlowRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(ReviewTaskUiState())
    val uiState: StateFlow<ReviewTaskUiState> = _uiState.asStateFlow()

    private val _events = Channel<ReviewTaskEvent>(capacity = Channel.BUFFERED)
    val events: Flow<ReviewTaskEvent> = _events.receiveAsFlow()

    private var finished = false

    /** True when the discard in progress came from Skip in the demo header. */
    private var discardSkipsDemo = false

    init {
        viewModelScope.launch {
            repository.flow.collect { flow ->
                if (finished) return@collect
                when (val analysis = flow.analysis) {
                    is DraftAnalysis.Task -> _uiState.update { state ->
                        // The draft of this screen is kept, for the reason in ReviewPlaceViewModel.
                        val draft = state.draft ?: analysis.draft
                        state.copy(draft = draft, errors = validateTaskCard(draft.card), isSample = flow.isSample)
                    }

                    else -> if (!_uiState.value.saving) finish(ReviewTaskEvent.Left)
                }
            }
        }
    }

    /** The switch screen opens in place of this one. See `ReviewPlaceViewModel.onSwitchKindStarted`. */
    fun onSwitchKindStarted() {
        finished = true
    }

    fun onCardChange(card: TaskCard) {
        val draft = _uiState.value.draft ?: return
        store(draft.withCard(card))
    }

    fun onChooseClick() = _uiState.update { it.copy(showChoices = true) }

    fun onChoiceDismiss() = _uiState.update { it.copy(showChoices = false) }

    /** The fields show that task. The edits of the task before stay in the draft. */
    fun onCandidatePicked(index: Int) {
        val draft = _uiState.value.draft ?: return
        _uiState.update { it.copy(showChoices = false) }
        store(draft.select(index))
    }

    private fun store(draft: TaskDraft) {
        _uiState.update { state ->
            state.copy(
                draft = draft,
                errors = validateTaskCard(draft.card),
                showInvalidNotice = false,
                error = null,
            )
        }
        viewModelScope.launch { repository.updateTaskDraft(draft) }
    }

    fun onSave() {
        val state = _uiState.value
        val card = state.card ?: return
        if (state.saving) return

        if (state.errors.isNotEmpty()) {
            _uiState.update { it.copy(showInvalidNotice = true) }
            return
        }

        _uiState.update { it.copy(saving = true, error = null, showInvalidNotice = false) }
        viewModelScope.launch {
            when (val result = repository.confirmTask(card)) {
                is AppResult.Success -> finish(
                    when {
                        state.isSample -> ReviewTaskEvent.SampleFinished(saved = true)
                        else -> ReviewTaskEvent.Saved(result.data)
                    },
                )

                is AppResult.Failure -> _uiState.update { it.copy(saving = false, error = result.error) }
            }
        }
    }

    fun onDiscardRequest() = requestDiscard(skipsDemo = false)

    fun onSkipDemo() = requestDiscard(skipsDemo = true)

    private fun requestDiscard(skipsDemo: Boolean) {
        discardSkipsDemo = skipsDemo
        if (_uiState.value.isSample) onDiscardConfirm() else _uiState.update { it.copy(showDiscardDialog = true) }
    }

    fun onDiscardDismiss() = _uiState.update { it.copy(showDiscardDialog = false) }

    fun onDiscardConfirm() {
        val endsDemo = _uiState.value.isSample && !discardSkipsDemo
        _uiState.update { it.copy(showDiscardDialog = false, saving = true) }
        viewModelScope.launch {
            repository.reject()
            finish(if (endsDemo) ReviewTaskEvent.SampleFinished(saved = false) else ReviewTaskEvent.Left)
        }
    }

    private suspend fun finish(event: ReviewTaskEvent) {
        finished = true
        _uiState.update { it.copy(saving = false) }
        _events.send(event)
    }
}

private inline fun MutableStateFlow<ReviewTaskUiState>.update(transform: (ReviewTaskUiState) -> ReviewTaskUiState) {
    value = transform(value)
}
