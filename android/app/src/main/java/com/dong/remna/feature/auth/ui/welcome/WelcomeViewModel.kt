package com.dong.remna.feature.auth.ui.welcome

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.auth.AuthErrorCodes
import com.dong.remna.core.domain.auth.AuthRepository
import com.dong.remna.core.domain.auth.EmailNext
import com.dong.remna.core.domain.auth.GoogleSignIn
import com.dong.remna.core.domain.auth.GoogleSignInResult
import com.dong.remna.core.domain.auth.normalizeEmail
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

data class WelcomeUiState(
    val email: String = "",
    val emailMissing: Boolean = false,
    val error: DomainError? = null,
    /** Any failure of "Continue with Google". The screen shows it as a toast, not under the form. */
    val googleError: DomainError? = null,
    val busy: Boolean = false,
    /** The user has just deleted their account. The screen says so until the next sign-in. */
    val accountDeleted: Boolean = false,
)

sealed interface WelcomeEvent {
    data class Password(val email: String) : WelcomeEvent

    data class Google(val email: String) : WelcomeEvent

    data class SignUp(val email: String) : WelcomeEvent

    data object SignedIn : WelcomeEvent
}

@HiltViewModel
class WelcomeViewModel
@Inject
constructor(private val auth: AuthRepository, private val googleSignIn: GoogleSignIn) :
    ViewModel() {

    private val _uiState = MutableStateFlow(WelcomeUiState())
    val uiState: StateFlow<WelcomeUiState> = _uiState.asStateFlow()

    private val _events = Channel<WelcomeEvent>(Channel.BUFFERED)
    val events: Flow<WelcomeEvent> = _events.receiveAsFlow()

    init {
        // Collected, not read once. This screen can open a moment before the value turns true:
        // a refresh that fails while the delete runs ends the session first.
        viewModelScope.launch {
            auth.accountDeleted.collect { deleted -> _uiState.update { it.copy(accountDeleted = deleted) } }
        }
    }

    fun onEmailChange(value: String) {
        _uiState.update { it.copy(email = value, emailMissing = false, error = null) }
    }

    fun onContinue() {
        val email = normalizeEmail(_uiState.value.email)
        if (email.isEmpty()) {
            _uiState.update { it.copy(emailMissing = true, error = null, email = email) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null, emailMissing = false, email = email) }
            when (val result = auth.checkEmail(email)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(busy = false) }
                    val event = when (result.data) {
                        EmailNext.Password -> WelcomeEvent.Password(email)
                        EmailNext.Google -> WelcomeEvent.Google(email)
                        EmailNext.Signup -> WelcomeEvent.SignUp(email)
                    }
                    _events.send(event)
                }

                is AppResult.Failure -> _uiState.update { it.copy(busy = false, error = result.error) }
            }
        }
    }

    fun onGoogleErrorShown() = _uiState.update { it.copy(googleError = null) }

    fun onGoogle() {
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null, googleError = null) }
            when (val google = googleSignIn.request()) {
                is GoogleSignInResult.Token -> when (val result = auth.signInWithGoogle(google.idToken)) {
                    is AppResult.Success -> {
                        _uiState.update { it.copy(busy = false) }
                        _events.send(WelcomeEvent.SignedIn)
                    }

                    is AppResult.Failure -> _uiState.update { it.copy(busy = false, googleError = result.error) }
                }

                GoogleSignInResult.Cancelled -> _uiState.update { it.copy(busy = false) }

                GoogleSignInResult.NotConfigured -> _uiState.update {
                    it.copy(busy = false, googleError = DomainError.GoogleSignInNotConfigured)
                }

                GoogleSignInResult.Failed -> _uiState.update { it.copy(busy = false, googleError = googleFailed()) }
            }
        }
    }
}

/** Same sentence as a rejected Google token: the sheet failed and the user can try again. */
private fun googleFailed() = DomainError.Api(
    status = 401,
    code = AuthErrorCodes.GOOGLE_TOKEN_INVALID,
    message = "",
)
