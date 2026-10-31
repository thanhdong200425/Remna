package com.dong.remna.feature.profile.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.feedback.FEEDBACK_MESSAGE_FIELD
import com.dong.remna.core.domain.feedback.FeedbackCategory
import com.dong.remna.core.domain.feedback.FeedbackRepository
import com.dong.remna.core.domain.feedback.MAX_FEEDBACK_CHARS
import com.dong.remna.core.domain.feedback.isFeedbackRateLimited
import com.dong.remna.core.domain.feedback.isInvalidFeedback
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

/** Why the message was not sent. The screen has one sentence for each. */
sealed interface FeedbackError {
    /** The server refused the message. [message] is its own sentence, written for users. */
    data class Refused(val message: String) : FeedbackError

    /** The user sent too many messages in the last 24 hours. */
    data object RateLimited : FeedbackError

    /** No answer, or a server error. The user can tap Send again. */
    data object Failed : FeedbackError
}

data class FeedbackUiState(
    val message: String = "",
    val category: FeedbackCategory = FeedbackCategory.Other,
    val sending: Boolean = false,
    val error: FeedbackError? = null,
) {
    /** The count under the field turns red, and Send is off. The text is not cut for the user. */
    val tooLong: Boolean get() = message.length > MAX_FEEDBACK_CHARS

    val canSend: Boolean get() = message.isNotBlank() && !tooLong && !sending
}

sealed interface FeedbackEvent {
    /** The message is on the server. The host goes back and shows a short message. */
    data object Sent : FeedbackEvent
}

/** Help & feedback: one message to the Remnas team. */
@HiltViewModel
class FeedbackViewModel
@Inject
constructor(private val feedback: FeedbackRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(FeedbackUiState())
    val uiState: StateFlow<FeedbackUiState> = _uiState.asStateFlow()

    private val _events = Channel<FeedbackEvent>(capacity = Channel.BUFFERED)
    val events: Flow<FeedbackEvent> = _events.receiveAsFlow()

    fun onMessageChange(message: String) = _uiState.update {
        if (it.sending) it else it.copy(message = message, error = null)
    }

    fun onCategoryChange(category: FeedbackCategory) = _uiState.update {
        if (it.sending) it else it.copy(category = category, error = null)
    }

    /**
     * `POST /feedback`. `sending` stays true after a success, so a second tap cannot send the
     * message twice while the screen closes.
     */
    fun send() {
        val state = _uiState.value
        if (!state.canSend) return
        _uiState.update { it.copy(sending = true, error = null) }
        viewModelScope.launch {
            when (val result = feedback.send(state.message.trim(), state.category)) {
                is AppResult.Success -> _events.send(FeedbackEvent.Sent)

                is AppResult.Failure ->
                    _uiState.update { it.copy(sending = false, error = result.error.toFeedbackError()) }
            }
        }
    }
}

private fun DomainError.toFeedbackError(): FeedbackError = when {
    isFeedbackRateLimited -> FeedbackError.RateLimited

    this is DomainError.Api && isInvalidFeedback ->
        FeedbackError.Refused(fieldErrors[FEEDBACK_MESSAGE_FIELD] ?: fieldErrors["category"] ?: message)

    else -> FeedbackError.Failed
}
