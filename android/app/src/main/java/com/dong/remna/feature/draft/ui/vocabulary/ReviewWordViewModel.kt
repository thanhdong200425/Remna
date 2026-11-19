package com.dong.remna.feature.draft.ui.vocabulary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.common.FieldMessage
import com.dong.remna.core.common.validateVocabularyCard
import com.dong.remna.core.domain.analysis.AnalysisFlowRepository
import com.dong.remna.core.domain.analysis.DraftAnalysis
import com.dong.remna.core.domain.vocabulary.VocabularyCard
import com.dong.remna.core.domain.vocabulary.VocabularyField
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The four parts of speech the model is asked for. Kotlin constants and **not** string resources:
 * the chip's label is the value sent to the server and stored on the item, so a translated label
 * would write a translated word into the database.
 */
private val PARTS_OF_SPEECH = listOf("noun", "verb", "adjective", "adverb")

data class ReviewWordUiState(
    val sourceSentence: String? = null,
    val card: VocabularyCard? = null,
    val errors: Map<VocabularyField, FieldMessage> = emptyMap(),
    val partsOfSpeech: List<String> = PARTS_OF_SPEECH,
    val saving: Boolean = false,
    /** Set when the user tapped Save with errors showing, cleared on the next edit. */
    val showInvalidNotice: Boolean = false,
    val showDiscardDialog: Boolean = false,
    val error: DomainError? = null,
    /** An onboarding sample: the screen shows the demo header, and Save and Discard end the demo. */
    val isSample: Boolean = false,
)

sealed interface ReviewWordEvent {
    /** Saved. The word's detail screen opens. */
    data class Saved(val itemId: String) : ReviewWordEvent

    /** Discarded, or there was nothing here to show. Home, quietly. */
    data object Left : ReviewWordEvent

    /** A vocabulary flow reached this screen with no word chosen yet. */
    data object OpenChooseWord : ReviewWordEvent

    /**
     * An onboarding sample was saved or discarded. Replaces [Saved] and [Left] for a sample. Skip
     * in the demo header sends [Left].
     */
    data class SampleFinished(val saved: Boolean) : ReviewWordEvent
}

/** Port of `expo/src/components/vocabulary-draft-card.tsx`. */
@HiltViewModel
class ReviewWordViewModel
@Inject
constructor(private val repository: AnalysisFlowRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(ReviewWordUiState())
    val uiState: StateFlow<ReviewWordUiState> = _uiState.asStateFlow()

    private val _events = Channel<ReviewWordEvent>(capacity = Channel.BUFFERED)
    val events: Flow<ReviewWordEvent> = _events.receiveAsFlow()

    private var finished = false

    /** True when the discard in progress came from Skip in the demo header. */
    private var discardSkipsDemo = false

    init {
        viewModelScope.launch {
            repository.flow.collect { flow ->
                if (finished) return@collect
                val analysis = flow.analysis
                val selection = flow.vocabularySelection

                when {
                    // A successful save empties the flow before `finished` is set. An empty flow
                    // while saving is this screen's own doing, not a reason to go Home — the same
                    // race Expo guards with its pathname check.
                    analysis !is DraftAnalysis.Vocabulary ->
                        if (!_uiState.value.saving) finish(ReviewWordEvent.Left)

                    selection == null -> finish(ReviewWordEvent.OpenChooseWord)

                    else -> _uiState.update { state ->
                        // The edited card wins: this collector also runs on Remna's own writes, and
                        // taking the stored copy back would undo the keystroke that caused them.
                        val card = state.card ?: selection.card
                        state.copy(
                            sourceSentence = analysis.draft.sourceSentence,
                            card = card,
                            errors = validateVocabularyCard(card),
                            partsOfSpeech = partsOfSpeechFor(card),
                            isSample = flow.isSample,
                        )
                    }
                }
            }
        }
    }

    fun onCardChange(card: VocabularyCard) {
        _uiState.update { state ->
            state.copy(
                card = card,
                errors = validateVocabularyCard(card),
                partsOfSpeech = partsOfSpeechFor(card),
                showInvalidNotice = false,
                error = null,
            )
        }
        // Persisted immediately so Back, Resume and a process death all return the user's own text.
        viewModelScope.launch { repository.updateVocabularyCard(card) }
    }

    /** Tapping the chip that is already chosen clears the field, as it does in Expo. */
    fun onPartOfSpeechToggle(part: String) {
        val card = _uiState.value.card ?: return
        onCardChange(card.copy(partOfSpeech = if (card.partOfSpeech == part) null else part))
    }

    fun onSave() {
        val state = _uiState.value
        val card = state.card ?: return
        if (state.saving) return

        // The button is never disabled, as in Expo: a disabled primary action says nothing about
        // what is wrong, and the notice plus the field rings do.
        if (state.errors.isNotEmpty()) {
            _uiState.update { it.copy(showInvalidNotice = true) }
            return
        }

        _uiState.update { it.copy(saving = true, error = null, showInvalidNotice = false) }
        viewModelScope.launch {
            when (val result = repository.confirmVocabulary(card)) {
                is AppResult.Success -> finish(
                    when {
                        state.isSample -> ReviewWordEvent.SampleFinished(saved = true)
                        else -> ReviewWordEvent.Saved(result.data)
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
            finish(if (endsDemo) ReviewWordEvent.SampleFinished(saved = false) else ReviewWordEvent.Left)
        }
    }

    private suspend fun finish(event: ReviewWordEvent) {
        finished = true
        _uiState.update { it.copy(saving = false) }
        _events.send(event)
    }

    private companion object {
        /** An unexpected value from the model is appended, so it stays selectable rather than
         * disappearing the moment the user taps another chip. */
        fun partsOfSpeechFor(card: VocabularyCard): List<String> {
            val part = card.partOfSpeech
            return if (part != null && part !in PARTS_OF_SPEECH) PARTS_OF_SPEECH + part else PARTS_OF_SPEECH
        }
    }
}

private inline fun MutableStateFlow<ReviewWordUiState>.update(transform: (ReviewWordUiState) -> ReviewWordUiState) {
    value = transform(value)
}
