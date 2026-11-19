@file:OptIn(ExperimentalTime::class)

package com.dong.remna.feature.draft.ui.reminder

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.common.FieldMessage
import com.dong.remna.core.common.validateReminderCard
import com.dong.remna.core.domain.analysis.AnalysisFlowRepository
import com.dong.remna.core.domain.analysis.DraftAnalysis
import com.dong.remna.core.domain.reminder.ReminderCard
import com.dong.remna.core.domain.reminder.ReminderDraft
import com.dong.remna.core.domain.reminder.ReminderField
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import java.time.Clock
import javax.inject.Inject
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

data class ReviewReminderUiState(
    /** The draft as this screen has it: the chosen reminder, and the user's edits. */
    val draft: ReminderDraft? = null,
    val errors: Map<ReminderField, FieldMessage> = emptyMap(),
    /** The date and time are before now. A warning, not an error: Save still works. */
    val isPast: Boolean = false,
    val saving: Boolean = false,
    /** Set when the user tapped Save with errors showing, cleared on the next edit. */
    val showInvalidNotice: Boolean = false,
    /** The sheet with every reminder of the draft is open. */
    val showChoices: Boolean = false,
    val showDiscardDialog: Boolean = false,
    val error: DomainError? = null,
    /** An onboarding sample: the screen shows the demo header, and Save and Discard end the demo. */
    val isSample: Boolean = false,
) {
    /** The reminder the fields show. */
    val card: ReminderCard? get() = draft?.card

    /** "Choose a different reminder" shows only when the draft has another one. */
    val canChooseAnother: Boolean get() = (draft?.candidates?.size ?: 0) > 1
}

sealed interface ReviewReminderEvent {
    /** Saved. The screen of the saved reminder opens. */
    data class Saved(val itemId: String) : ReviewReminderEvent

    /** Discarded, or there was nothing here to show. Home, quietly. */
    data object Left : ReviewReminderEvent

    /** An onboarding sample was saved or discarded, when the AI read a sample as a reminder. */
    data class SampleFinished(val saved: Boolean) : ReviewReminderEvent
}

/**
 * The review screen of a reminder draft. New in step 4. It works like `ReviewTaskViewModel`, and
 * it also says when the date and time have passed.
 */
@HiltViewModel
class ReviewReminderViewModel
@Inject
constructor(
    private val repository: AnalysisFlowRepository,
    private val clock: Clock,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReviewReminderUiState())
    val uiState: StateFlow<ReviewReminderUiState> = _uiState.asStateFlow()

    private val _events = Channel<ReviewReminderEvent>(capacity = Channel.BUFFERED)
    val events: Flow<ReviewReminderEvent> = _events.receiveAsFlow()

    private var finished = false

    /** True when the discard in progress came from Skip in the demo header. */
    private var discardSkipsDemo = false

    init {
        viewModelScope.launch {
            repository.flow.collect { flow ->
                if (finished) return@collect
                when (val analysis = flow.analysis) {
                    is DraftAnalysis.Reminder -> _uiState.update { state ->
                        // The draft of this screen is kept, for the reason in ReviewPlaceViewModel.
                        val draft = state.draft ?: analysis.draft
                        state.copy(
                            draft = draft,
                            errors = validateReminderCard(draft.card),
                            isPast = isPast(draft),
                            isSample = flow.isSample,
                        )
                    }

                    else -> if (!_uiState.value.saving) finish(ReviewReminderEvent.Left)
                }
            }
        }
    }

    /** The switch screen opens in place of this one. See `ReviewPlaceViewModel.onSwitchKindStarted`. */
    fun onSwitchKindStarted() {
        finished = true
    }

    fun onCardChange(card: ReminderCard) {
        val draft = _uiState.value.draft ?: return
        store(draft.withCard(card))
    }

    fun onChooseClick() = _uiState.update { it.copy(showChoices = true) }

    fun onChoiceDismiss() = _uiState.update { it.copy(showChoices = false) }

    /** The fields show that reminder. The edits of the reminder before stay in the draft. */
    fun onCandidatePicked(index: Int) {
        val draft = _uiState.value.draft ?: return
        _uiState.update { it.copy(showChoices = false) }
        store(draft.select(index))
    }

    private fun store(draft: ReminderDraft) {
        _uiState.update { state ->
            state.copy(
                draft = draft,
                errors = validateReminderCard(draft.card),
                isPast = isPast(draft),
                showInvalidNotice = false,
                error = null,
            )
        }
        viewModelScope.launch { repository.updateReminderDraft(draft) }
    }

    /** Read in the zone of the draft, the zone the user meant the time in. */
    private fun isPast(draft: ReminderDraft): Boolean {
        val card = draft.card
        val date = card.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return false
        val time = card.time?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: return false
        val zone = runCatching { TimeZone.of(draft.timeZone) }.getOrNull() ?: return false
        return LocalDateTime(date, time).toInstant(zone) < Instant.fromEpochMilliseconds(clock.millis())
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
            when (val result = repository.confirmReminder(card)) {
                is AppResult.Success -> finish(
                    when {
                        state.isSample -> ReviewReminderEvent.SampleFinished(saved = true)
                        else -> ReviewReminderEvent.Saved(result.data)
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
            finish(if (endsDemo) ReviewReminderEvent.SampleFinished(saved = false) else ReviewReminderEvent.Left)
        }
    }

    private suspend fun finish(event: ReviewReminderEvent) {
        finished = true
        _uiState.update { it.copy(saving = false) }
        _events.send(event)
    }
}

private inline fun MutableStateFlow<ReviewReminderUiState>.update(
    transform: (ReviewReminderUiState) -> ReviewReminderUiState,
) {
    value = transform(value)
}
