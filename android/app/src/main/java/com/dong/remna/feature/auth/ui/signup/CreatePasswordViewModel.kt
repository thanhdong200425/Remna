package com.dong.remna.feature.auth.ui.signup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.auth.AuthRepository
import com.dong.remna.core.domain.auth.SignUpPasswordStore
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

data class CreatePasswordUiState(
    val email: String,
    val password: String = "",
    val error: DomainError? = null,
    val busy: Boolean = false,
)

data class CreatePasswordEvent(val resendAfterSeconds: Int)

@HiltViewModel(assistedFactory = CreatePasswordViewModel.Factory::class)
class CreatePasswordViewModel
@AssistedInject
constructor(
    @Assisted val email: String,
    private val auth: AuthRepository,
    private val passwords: SignUpPasswordStore,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(email: String): CreatePasswordViewModel
    }

    private val _uiState = MutableStateFlow(CreatePasswordUiState(email = email))
    val uiState: StateFlow<CreatePasswordUiState> = _uiState.asStateFlow()

    private val _events = Channel<CreatePasswordEvent>(Channel.BUFFERED)
    val events: Flow<CreatePasswordEvent> = _events.receiveAsFlow()

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, error = null) }
    }

    fun onCreateAccount() {
        val password = _uiState.value.password
        if (password.isEmpty() || _uiState.value.busy) return
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            when (val result = auth.signUp(email, password)) {
                is AppResult.Success -> {
                    // Kept for the resend, which repeats POST /auth/signup, and for Credential
                    // Manager after the code is verified. Not written to disk.
                    passwords.remember(email, password)
                    _uiState.update { it.copy(busy = false) }
                    _events.send(CreatePasswordEvent(result.data.resendAfterSeconds))
                }

                is AppResult.Failure -> _uiState.update { it.copy(busy = false, error = result.error) }
            }
        }
    }
}
