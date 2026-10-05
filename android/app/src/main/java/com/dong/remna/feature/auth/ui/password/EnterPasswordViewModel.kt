package com.dong.remna.feature.auth.ui.password

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.auth.AuthRepository
import com.dong.remna.core.domain.auth.CodePurpose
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

data class EnterPasswordUiState(
    val email: String,
    val password: String = "",
    val error: DomainError? = null,
    val busy: Boolean = false,
)

sealed interface EnterPasswordEvent {
    data class Code(val purpose: CodePurpose, val resendAfterSeconds: Int) : EnterPasswordEvent

    data object SignedIn : EnterPasswordEvent
}

@HiltViewModel(assistedFactory = EnterPasswordViewModel.Factory::class)
class EnterPasswordViewModel
@AssistedInject
constructor(
    @Assisted val email: String,
    private val auth: AuthRepository,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(email: String): EnterPasswordViewModel
    }

    private val _uiState = MutableStateFlow(EnterPasswordUiState(email = email))
    val uiState: StateFlow<EnterPasswordUiState> = _uiState.asStateFlow()

    private val _events = Channel<EnterPasswordEvent>(Channel.BUFFERED)
    val events: Flow<EnterPasswordEvent> = _events.receiveAsFlow()

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, error = null) }
    }

    fun onSignIn() {
        val password = _uiState.value.password
        if (password.isEmpty() || _uiState.value.busy) return
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            when (val result = auth.logIn(email, password)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(busy = false) }
                    _events.send(EnterPasswordEvent.SignedIn)
                }

                is AppResult.Failure -> _uiState.update { it.copy(busy = false, error = result.error) }
            }
        }
    }

    fun onEmailCode() = sendCode(CodePurpose.Login)

    fun onForgotPassword() = sendCode(CodePurpose.PasswordReset)

    private fun sendCode(purpose: CodePurpose) {
        if (_uiState.value.busy) return
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            when (val result = auth.requestCode(email, purpose)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(busy = false) }
                    _events.send(EnterPasswordEvent.Code(purpose, result.data.resendAfterSeconds))
                }

                is AppResult.Failure -> _uiState.update { it.copy(busy = false, error = result.error) }
            }
        }
    }
}
