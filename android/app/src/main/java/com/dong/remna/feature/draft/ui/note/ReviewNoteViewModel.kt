package com.dong.remna.feature.draft.ui.note

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.common.FieldMessage
import com.dong.remna.core.common.validateNoteDraft
import com.dong.remna.core.domain.analysis.AnalysisFlowRepository
import com.dong.remna.core.domain.analysis.DraftAnalysis
import com.dong.remna.core.domain.note.NoteDraft
import com.dong.remna.core.domain.note.NoteField
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ReviewNoteUiState(
    /** The draft as this screen has it, with the user's edits. */
    val draft: NoteDraft? = null,
    val errors: Map<NoteField, FieldMessage> = emptyMap(),
    val saving: Boolean = false,
    /** Set when the user tapped Save with errors showing, cleared on the next edit. */
    val showInvalidNotice: Boolean = false,
    val showDiscardDialog: Boolean = false,
    val error: DomainError? = null,
    /** An onboarding sample: the screen shows the demo header, and Save and Discard end the demo. */
    val isSample: Boolean = false,
)

sealed interface ReviewNoteEvent {
    /** Saved. The screen of the saved note opens. */
    data class Saved(val itemId: String) : ReviewNoteEvent

    /** Discarded, or there was nothing here to show. Home, quietly. */
    data object Left : ReviewNoteEvent

    /**
     * An onboarding sample was saved or discarded. Replaces [Saved] and [Left] for a sample. No
     * sample is a note, so this happens only when the AI reads a sample screenshot as a note.
     */
    data class SampleFinished(val saved: Boolean) : ReviewNoteEvent
}

/**
 * The review screen of a note draft. New in step 5.
 *
 * It follows `ReviewPlaceViewModel`, with one difference: a screenshot gives one note, so there is
 * no list of candidates and no sheet to choose from.
 */
@HiltViewModel
class ReviewNoteViewModel
@Inject
constructor(private val repository: AnalysisFlowRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(ReviewNoteUiState())
    val uiState: StateFlow<ReviewNoteUiState> = _uiState.asStateFlow()

    private val _events = Channel<ReviewNoteEvent>(capacity = Channel.BUFFERED)
    val events: Flow<ReviewNoteEvent> = _events.receiveAsFlow()

    private var finished = false

    /** True when the discard in progress came from Skip in the demo header. */
    private var discardSkipsDemo = false

    init {
        viewModelScope.launch {
            repository.flow.collect { flow ->
                if (finished) return@collect
                when (val analysis = flow.analysis) {
                    is DraftAnalysis.Note -> _uiState.update { state ->
                        // The draft of this screen is kept: this collector also runs on the
                        // writes of this screen, and the stored copy would undo the keystroke
                        // that caused them.
                        val draft = state.draft ?: analysis.draft
                        state.copy(draft = draft, errors = validateNoteDraft(draft), isSample = flow.isSample)
                    }

                    // A successful save empties the flow before `finished` is set. An empty flow
                    // while saving is the work of this screen, not a reason to go Home.
                    else -> if (!_uiState.value.saving) finish(ReviewNoteEvent.Left)
                }
            }
        }
    }

    /**
     * The user asked for another kind, and the switch screen is opening in place of this one.
     *
     * From here the flow changes kind under this screen. The watcher above would read that as
     * "nothing to show" and send the user Home, on top of the navigation of the switch screen.
     * Called before that navigation, so the flag is set before any such write.
     */
    fun onSwitchKindStarted() {
        finished = true
    }

    fun onDraftChange(draft: NoteDraft) {
        if (_uiState.value.draft == null) return
        _uiState.update { state ->
            state.copy(
                draft = draft,
                errors = validateNoteDraft(draft),
                showInvalidNotice = false,
                error = null,
            )
        }
        // Stored at once, so Back, Resume and a process death all return the user's own text.
        viewModelScope.launch { repository.updateNoteDraft(draft) }
    }

    fun onSave() {
        val state = _uiState.value
        val draft = state.draft ?: return
        if (state.saving) return

        // The button is never disabled, as on the other review screens: a disabled button does
        // not say what is wrong, and the notice with the field errors does.
        if (state.errors.isNotEmpty()) {
            _uiState.update { it.copy(showInvalidNotice = true) }
            return
        }

        _uiState.update { it.copy(saving = true, error = null, showInvalidNotice = false) }
        viewModelScope.launch {
            when (val result = repository.confirmNote(draft)) {
                is AppResult.Success -> finish(
                    when {
                        state.isSample -> ReviewNoteEvent.SampleFinished(saved = true)
                        else -> ReviewNoteEvent.Saved(result.data)
                    },
                )

                is AppResult.Failure -> _uiState.update { it.copy(saving = false, error = result.error) }
            }
        }
    }

    /** A sample is discarded without asking: it is made-up content, so nothing of the user's is lost. */
    fun onDiscardRequest() = requestDiscard(skipsDemo = false)

    /** Skip in the demo header: discard the sample and open Home, without the share guide. */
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
            finish(if (endsDemo) ReviewNoteEvent.SampleFinished(saved = false) else ReviewNoteEvent.Left)
        }
    }

    private suspend fun finish(event: ReviewNoteEvent) {
        finished = true
        _uiState.update { it.copy(saving = false) }
        _events.send(event)
    }
}

private inline fun MutableStateFlow<ReviewNoteUiState>.update(transform: (ReviewNoteUiState) -> ReviewNoteUiState) {
    value = transform(value)
}
