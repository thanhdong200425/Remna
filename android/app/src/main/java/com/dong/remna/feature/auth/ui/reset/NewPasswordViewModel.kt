package com.dong.remna.feature.auth.ui.reset

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.auth.AuthCodeRejection
import com.dong.remna.core.domain.auth.AuthErrorCodes
import com.dong.remna.core.domain.auth.AuthRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NewPasswordUiState(
    val email: String,
    val code: String,
    val password: String = "",
    val error: DomainError? = null,
    val busy: Boolean = false,
)

sealed interface NewPasswordEvent {
    data object SignedIn : NewPasswordEvent

    data object InvalidCode : NewPasswordEvent
}

@HiltViewModel(assistedFactory = NewPasswordViewModel.Factory::class)
class NewPasswordViewModel
@AssistedInject
constructor(
    @Assisted("email") val email: String,
    @Assisted("code") val code: String,
    private val auth: AuthRepository,
    private val rejections: AuthCodeRejection,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(@Assisted("email") email: String, @Assisted("code") code: String): NewPasswordViewModel
    }

    private val _uiState = MutableStateFlow(NewPasswordUiState(email = email, code = code))
    val uiState: StateFlow<NewPasswordUiState> = _uiState.asStateFlow()

    private val _events = Channel<NewPasswordEvent>(Channel.BUFFERED)
    val events: Flow<NewPasswordEvent> = _events.receiveAsFlow()

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, error = null) }
    }

    fun onSave() {
        val password = _uiState.value.password
        if (password.isEmpty() || _uiState.value.busy) return
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            when (val result = auth.resetPassword(email, code, password)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(busy = false) }
                    _events.send(NewPasswordEvent.SignedIn)
                }

                is AppResult.Failure -> {
                    val rejected = (result.error as? DomainError.Api)?.code == AuthErrorCodes.INVALID_CODE
                    if (rejected) {
                        rejections.invalidate(email)
                        _uiState.update { it.copy(busy = false) }
                        _events.send(NewPasswordEvent.InvalidCode)
                    } else {
                        _uiState.update { it.copy(busy = false, error = result.error) }
                    }
                }
            }
        }
    }
}
