package com.dong.remna.feature.draft.ui.contact

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.common.FieldMessage
import com.dong.remna.core.common.validateContactCard
import com.dong.remna.core.domain.analysis.AnalysisFlowRepository
import com.dong.remna.core.domain.analysis.DraftAnalysis
import com.dong.remna.core.domain.contact.ContactCard
import com.dong.remna.core.domain.contact.ContactDraft
import com.dong.remna.core.domain.contact.ContactField
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ReviewContactUiState(
    /** The draft as this screen has it: the chosen contact, and the user's edits. */
    val draft: ContactDraft? = null,
    val errors: Map<ContactField, FieldMessage> = emptyMap(),
    val saving: Boolean = false,
    /** Set when the user tapped Save with errors showing, cleared on the next edit. */
    val showInvalidNotice: Boolean = false,
    /** The sheet with every contact of the draft is open. */
    val showChoices: Boolean = false,
    val showDiscardDialog: Boolean = false,
    val error: DomainError? = null,
    /** An onboarding sample: the screen shows the demo header, and Save and Discard end the demo. */
    val isSample: Boolean = false,
) {
    /** The contact the fields show. */
    val card: ContactCard? get() = draft?.card

    /** "Choose a different contact" shows only when the draft has another one. */
    val canChooseAnother: Boolean get() = (draft?.candidates?.size ?: 0) > 1
}

sealed interface ReviewContactEvent {
    /** Saved. The screen of the saved contact opens. */
    data class Saved(val itemId: String) : ReviewContactEvent

    /** Discarded, or there was nothing here to show. Home, quietly. */
    data object Left : ReviewContactEvent

    /**
     * An onboarding sample was saved or discarded. Replaces [Saved] and [Left] for a sample. No
     * sample is a contact, so this happens only when the AI reads a sample screenshot as a contact.
     */
    data class SampleFinished(val saved: Boolean) : ReviewContactEvent
}

/**
 * The review screen of a contact draft. New in step 3.
 *
 * It is the contact twin of `ReviewPlaceViewModel`: the chosen contact and the edits are inside
 * the draft, one write ([AnalysisFlowRepository.updateContactDraft]) stores both, and
 * [onSwitchKindStarted] is here because the screen has the kind chips.
 *
 * A row of phones or emails can be empty while the user edits. The server drops the empty rows.
 */
@HiltViewModel
class ReviewContactViewModel
@Inject
constructor(private val repository: AnalysisFlowRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(ReviewContactUiState())
    val uiState: StateFlow<ReviewContactUiState> = _uiState.asStateFlow()

    private val _events = Channel<ReviewContactEvent>(capacity = Channel.BUFFERED)
    val events: Flow<ReviewContactEvent> = _events.receiveAsFlow()

    private var finished = false

    /** True when the discard in progress came from Skip in the demo header. */
    private var discardSkipsDemo = false

    init {
        viewModelScope.launch {
            repository.flow.collect { flow ->
                if (finished) return@collect
                when (val analysis = flow.analysis) {
                    is DraftAnalysis.Contact -> _uiState.update { state ->
                        // The draft of this screen is kept: this collector also runs on the
                        // writes of this screen, and the stored copy would undo the keystroke
                        // that caused them.
                        val draft = state.draft ?: analysis.draft
                        state.copy(draft = draft, errors = validateContactCard(draft.card), isSample = flow.isSample)
                    }

                    // A successful save empties the flow before `finished` is set. An empty flow
                    // while saving is the work of this screen, not a reason to go Home.
                    else -> if (!_uiState.value.saving) finish(ReviewContactEvent.Left)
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

    fun onCardChange(card: ContactCard) {
        val draft = _uiState.value.draft ?: return
        store(draft.withCard(card))
    }

    fun onChooseClick() = _uiState.update { it.copy(showChoices = true) }

    fun onChoiceDismiss() = _uiState.update { it.copy(showChoices = false) }

    /** The fields show that contact. The edits of the contact before stay in the draft. */
    fun onCandidatePicked(index: Int) {
        val draft = _uiState.value.draft ?: return
        _uiState.update { it.copy(showChoices = false) }
        store(draft.select(index))
    }

    private fun store(draft: ContactDraft) {
        _uiState.update { state ->
            state.copy(
                draft = draft,
                errors = validateContactCard(draft.card),
                showInvalidNotice = false,
                error = null,
            )
        }
        // Stored at once, so Back, Resume and a process death all return the user's own text.
        viewModelScope.launch { repository.updateContactDraft(draft) }
    }

    fun onSave() {
        val state = _uiState.value
        val card = state.card ?: return
        if (state.saving) return

        // The button is never disabled, as on the other review screens: a disabled button does
        // not say what is wrong, and the notice with the field errors does.
        if (state.errors.isNotEmpty()) {
            _uiState.update { it.copy(showInvalidNotice = true) }
            return
        }

        _uiState.update { it.copy(saving = true, error = null, showInvalidNotice = false) }
        viewModelScope.launch {
            when (val result = repository.confirmContact(card)) {
                is AppResult.Success -> finish(
                    when {
                        state.isSample -> ReviewContactEvent.SampleFinished(saved = true)
                        else -> ReviewContactEvent.Saved(result.data)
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
            finish(if (endsDemo) ReviewContactEvent.SampleFinished(saved = false) else ReviewContactEvent.Left)
        }
    }

    private suspend fun finish(event: ReviewContactEvent) {
        finished = true
        _uiState.update { it.copy(saving = false) }
        _events.send(event)
    }
}

private inline fun MutableStateFlow<ReviewContactUiState>.update(
    transform: (ReviewContactUiState) -> ReviewContactUiState,
) {
    value = transform(value)
}
