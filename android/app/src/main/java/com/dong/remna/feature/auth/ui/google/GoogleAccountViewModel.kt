package com.dong.remna.feature.auth.ui.google

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.auth.AuthErrorCodes
import com.dong.remna.core.domain.auth.AuthRepository
import com.dong.remna.core.domain.auth.CodePurpose
import com.dong.remna.core.domain.auth.GoogleSignIn
import com.dong.remna.core.domain.auth.GoogleSignInResult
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

data class GoogleAccountUiState(
    val email: String,
    val error: DomainError? = null,
    /** Any failure of "Continue with Google". The screen shows it as a toast, not under the form. */
    val googleError: DomainError? = null,
    val busy: Boolean = false,
)

sealed interface GoogleAccountEvent {
    data class Code(val resendAfterSeconds: Int) : GoogleAccountEvent

    data object SignedIn : GoogleAccountEvent
}

@HiltViewModel(assistedFactory = GoogleAccountViewModel.Factory::class)
class GoogleAccountViewModel
@AssistedInject
constructor(
    @Assisted val email: String,
    private val auth: AuthRepository,
    private val googleSignIn: GoogleSignIn,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(email: String): GoogleAccountViewModel
    }

    private val _uiState = MutableStateFlow(GoogleAccountUiState(email = email))
    val uiState: StateFlow<GoogleAccountUiState> = _uiState.asStateFlow()

    private val _events = Channel<GoogleAccountEvent>(Channel.BUFFERED)
    val events: Flow<GoogleAccountEvent> = _events.receiveAsFlow()

    fun onGoogleErrorShown() = _uiState.update { it.copy(googleError = null) }

    fun onGoogle() {
        if (_uiState.value.busy) return
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null, googleError = null) }
            when (val google = googleSignIn.request()) {
                is GoogleSignInResult.Token -> when (val result = auth.signInWithGoogle(google.idToken)) {
                    is AppResult.Success -> {
                        _uiState.update { it.copy(busy = false) }
                        _events.send(GoogleAccountEvent.SignedIn)
                    }

                    is AppResult.Failure -> _uiState.update { it.copy(busy = false, googleError = result.error) }
                }

                GoogleSignInResult.Cancelled -> _uiState.update { it.copy(busy = false) }

                GoogleSignInResult.NotConfigured -> _uiState.update {
                    it.copy(busy = false, googleError = DomainError.GoogleSignInNotConfigured)
                }

                GoogleSignInResult.Failed -> _uiState.update {
                    it.copy(busy = false, googleError = DomainError.Api(401, AuthErrorCodes.GOOGLE_TOKEN_INVALID, ""))
                }
            }
        }
    }

    fun onEmailCode() {
        if (_uiState.value.busy) return
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null, googleError = null) }
            when (val result = auth.requestCode(email, CodePurpose.Login)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(busy = false) }
                    _events.send(GoogleAccountEvent.Code(result.data.resendAfterSeconds))
                }

                is AppResult.Failure -> _uiState.update { it.copy(busy = false, error = result.error) }
            }
        }
    }
}
