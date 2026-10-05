package com.dong.remna.feature.auth.ui.code

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.auth.AuthCodeRejection
import com.dong.remna.core.domain.auth.AuthErrorCodes
import com.dong.remna.core.domain.auth.AuthRepository
import com.dong.remna.core.domain.auth.CodePurpose
import com.dong.remna.core.domain.auth.SignUpPasswordStore
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EnterCodeUiState(
    val email: String,
    val purpose: CodePurpose,
    val code: String = "",
    val secondsRemaining: Int,
    val busy: Boolean = false,
    val error: DomainError? = null,
)

sealed interface EnterCodeEvent {
    data object SignedIn : EnterCodeEvent

    data class NewPassword(val code: String) : EnterCodeEvent
}

@HiltViewModel(assistedFactory = EnterCodeViewModel.Factory::class)
class EnterCodeViewModel
@AssistedInject
constructor(
    @Assisted val email: String,
    @Assisted val purpose: CodePurpose,
    @Assisted resendAfterSeconds: Int,
    private val auth: AuthRepository,
    private val passwords: SignUpPasswordStore,
    rejections: AuthCodeRejection,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(email: String, purpose: CodePurpose, resendAfterSeconds: Int): EnterCodeViewModel
    }

    private val _uiState = MutableStateFlow(
        EnterCodeUiState(email = email, purpose = purpose, secondsRemaining = resendAfterSeconds),
    )
    val uiState: StateFlow<EnterCodeUiState> = _uiState.asStateFlow()

    private val _events = Channel<EnterCodeEvent>(Channel.BUFFERED)
    val events: Flow<EnterCodeEvent> = _events.receiveAsFlow()

    private var countdown: Job? = null

    init {
        startCountdown(resendAfterSeconds)
        viewModelScope.launch {
            rejections.invalidations.collect { rejected ->
                if (rejected == email) {
                    _uiState.update {
                        it.copy(
                            code = "",
                            error = DomainError.Api(
                                status = 400,
                                code = AuthErrorCodes.INVALID_CODE,
                                message = "",
                            ),
                        )
                    }
                }
            }
        }
    }

    fun onCodeChange(value: String) {
        val digits = value.filter(Char::isDigit).take(CODE_LENGTH)
        val previous = _uiState.value.code
        _uiState.update { it.copy(code = digits, error = null) }
        if (digits.length == CODE_LENGTH && previous.length < CODE_LENGTH && !_uiState.value.busy) {
            submit(digits)
        }
    }

    fun onResend() {
        if (_uiState.value.secondsRemaining > 0 || _uiState.value.busy) return
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            val result = when (purpose) {
                CodePurpose.Signup -> {
                    val password = passwords.passwordFor(email)
                    if (password == null) {
                        _uiState.update {
                            it.copy(
                                busy = false,
                                error = DomainError.Unknown(IllegalStateException("no signup password")),
                            )
                        }
                        return@launch
                    }
                    auth.signUp(email, password)
                }

                CodePurpose.Login -> auth.requestCode(email, CodePurpose.Login)

                CodePurpose.PasswordReset -> auth.requestCode(email, CodePurpose.PasswordReset)
            }
            when (result) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(busy = false) }
                    startCountdown(result.data.resendAfterSeconds)
                }

                is AppResult.Failure -> _uiState.update { it.copy(busy = false, error = result.error) }
            }
        }
    }

    private fun submit(code: String) {
        if (purpose == CodePurpose.PasswordReset) {
            viewModelScope.launch { _events.send(EnterCodeEvent.NewPassword(code)) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            val result = when (purpose) {
                CodePurpose.Signup -> {
                    val password = passwords.passwordFor(email).orEmpty()
                    auth.verifySignUp(email, code, password)
                }

                CodePurpose.Login -> auth.logInWithCode(email, code)

                CodePurpose.PasswordReset -> return@launch
            }
            when (result) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(busy = false) }
                    _events.send(EnterCodeEvent.SignedIn)
                }

                is AppResult.Failure -> _uiState.update { it.copy(busy = false, error = result.error) }
            }
        }
    }

    private fun startCountdown(seconds: Int) {
        countdown?.cancel()
        _uiState.update { it.copy(secondsRemaining = seconds.coerceAtLeast(0)) }
        countdown = viewModelScope.launch {
            var left = seconds.coerceAtLeast(0)
            while (left > 0) {
                delay(1_000)
                left -= 1
                _uiState.update { it.copy(secondsRemaining = left) }
            }
        }
    }

    private companion object {
        const val CODE_LENGTH = 6
    }
}
