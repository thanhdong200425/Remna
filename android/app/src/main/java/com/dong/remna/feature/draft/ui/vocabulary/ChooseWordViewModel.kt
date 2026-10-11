package com.dong.remna.feature.draft.ui.vocabulary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.common.SentenceSegment
import com.dong.remna.core.common.segmentSentence
import com.dong.remna.core.domain.analysis.AnalysisFlowRepository
import com.dong.remna.core.domain.analysis.DraftAnalysis
import com.dong.remna.core.domain.vocabulary.VocabularyCandidate
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Which of the two local messages the typed-word field is showing. */
enum class TermProblem {
    /** The field was empty when Look up was tapped. */
    Empty,

    /** The server answered, but selected nothing. */
    NotSelected,
}

data class ChooseWordUiState(
    val sourceSentence: String? = null,
    val segments: List<SentenceSegment> = emptyList(),
    /**
     * Candidates that are not in the sentence, so there is nowhere to tap for them. Usually a word
     * the user typed earlier. These get chips; the ones inside the sentence do not, because that
     * would show the same word twice.
     */
    val unmatched: List<VocabularyCandidate> = emptyList(),
    val candidateCount: Int = 0,
    val selected: VocabularyCandidate? = null,
    val typedTerm: String = "",
    val looking: Boolean = false,
    val termProblem: TermProblem? = null,
    val error: DomainError? = null,
    val showDiscardDialog: Boolean = false,
    /** An onboarding sample: the screen shows the demo header, and Discard ends the demo. */
    val isSample: Boolean = false,
) {
    val canContinue: Boolean get() = selected != null && !looking
}

sealed interface ChooseWordEvent {
    /** A word is chosen; the review card is next. */
    data object OpenReview : ChooseWordEvent

    /** Discarded, or there was nothing here to show. Home, quietly. */
    data object Left : ChooseWordEvent

    /**
     * An onboarding sample was discarded with the Discard button. Replaces [Left] for a sample.
     * Skip in the demo header sends [Left].
     */
    data object SampleDiscarded : ChooseWordEvent
}

/**
 * Port of `expo/src/components/word-choice-screen.tsx`.
 *
 * Tapping a listed candidate is a local write: its card arrived with the analyze answer. Only the
 * typed-word fallback reaches the server, and it is the one thing on this screen that can fail.
 */
@HiltViewModel
class ChooseWordViewModel
@Inject
constructor(private val repository: AnalysisFlowRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(ChooseWordUiState())
    val uiState: StateFlow<ChooseWordUiState> = _uiState.asStateFlow()

    private val _events = Channel<ChooseWordEvent>(capacity = Channel.BUFFERED)
    val events: Flow<ChooseWordEvent> = _events.receiveAsFlow()

    /** Same latch as `DraftViewModel`: the watcher must not navigate after the screen is leaving. */
    private var finished = false

    /** True when the discard in progress came from Skip in the demo header. */
    private var discardSkipsDemo = false

    init {
        viewModelScope.launch {
            repository.flow.collect { flow ->
                if (finished) return@collect
                val analysis = flow.analysis
                if (analysis !is DraftAnalysis.Vocabulary) {
                    finish(ChooseWordEvent.Left)
                    return@collect
                }

                val draft = analysis.draft
                // Re-segmented on every write, so a typed word appears in the sentence straight away
                // when it happens to be there.
                val segmentation = segmentSentence(draft.sourceSentence, draft.candidates)
                val selectedTerm = flow.vocabularySelection?.selectedTerm
                _uiState.update { state ->
                    state.copy(
                        sourceSentence = draft.sourceSentence,
                        segments = segmentation.segments,
                        unmatched = segmentation.unmatched,
                        candidateCount = draft.candidates.size,
                        selected = draft.candidates.firstOrNull { it.card.term == selectedTerm },
                        isSample = flow.isSample,
                    )
                }
            }
        }
    }

    /**
     * The user asked for another kind, and the switch screen is opening in place of this one.
     *
     * From here the flow changes kind under this screen. The watcher would read that as "this is
     * the wrong screen" and answer with a navigation of its own, on top of the one the switch
     * screen makes. Called before the navigation, so the latch is set before any such write.
     */
    fun onSwitchKindStarted() {
        finished = true
    }

    fun onChoose(candidate: VocabularyCandidate) {
        _uiState.update { it.copy(termProblem = null, error = null) }
        viewModelScope.launch { repository.selectCandidate(candidate) }
    }

    fun onTypedTermChange(value: String) = _uiState.update { it.copy(typedTerm = value, termProblem = null) }

    fun onContinue() {
        if (!_uiState.value.canContinue) return
        viewModelScope.launch { finish(ChooseWordEvent.OpenReview) }
    }

    /**
     * The typed-word fallback.
     *
     * A blank field is answered here rather than at the server: it would only come back as a 400,
     * and the user would have paid a round trip to be told what the screen already knows.
     */
    fun onLookUp() {
        val state = _uiState.value
        if (state.looking) return
        val term = state.typedTerm.trim()
        if (term.isEmpty()) {
            _uiState.update { it.copy(termProblem = TermProblem.Empty) }
            return
        }

        _uiState.update { it.copy(looking = true, termProblem = null, error = null) }
        viewModelScope.launch {
            when (val result = repository.submitTerm(term)) {
                is AppResult.Success ->
                    if (result.data) {
                        _uiState.update { it.copy(looking = false, typedTerm = "") }
                        finish(ChooseWordEvent.OpenReview)
                    } else {
                        _uiState.update { it.copy(looking = false, termProblem = TermProblem.NotSelected) }
                    }

                is AppResult.Failure -> _uiState.update { it.copy(looking = false, error = result.error) }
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
        // Latched before the reject, not after. The reject empties the flow, and the watcher would
        // read that as "nothing here" and send Left before this sends its own event.
        finished = true
        _uiState.update { it.copy(showDiscardDialog = false, looking = true) }
        viewModelScope.launch {
            repository.reject()
            // Leaving is not allowed to fail: reject clears the flow even when the cancel did not go
            // through, so there is nothing left here to stay for.
            finish(if (endsDemo) ChooseWordEvent.SampleDiscarded else ChooseWordEvent.Left)
        }
    }

    private suspend fun finish(event: ChooseWordEvent) {
        finished = true
        _uiState.update { it.copy(looking = false) }
        _events.send(event)
    }
}

private inline fun MutableStateFlow<ChooseWordUiState>.update(transform: (ChooseWordUiState) -> ChooseWordUiState) {
    value = transform(value)
}
