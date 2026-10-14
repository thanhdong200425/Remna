package com.dong.remna.feature.profile.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.auth.AuthErrorCodes
import com.dong.remna.core.domain.auth.AuthFields
import com.dong.remna.core.domain.auth.AuthRepository
import com.dong.remna.core.domain.auth.MAX_DISPLAY_NAME_CHARS
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Why the name was not saved. The screen has one sentence for each. */
sealed interface NameError {
    /** Longer than [MAX_DISPLAY_NAME_CHARS]. Checked on the phone, so no request is sent. */
    data object TooLong : NameError

    /** The server refused the name. [message] is its own sentence, written for users. */
    data class Refused(val message: String) : NameError

    /** No answer, or a server error. The user can tap Save again. */
    data object Failed : NameError
}

/**
 * @param name the text in the Name field.
 * @param savedName the name on the server, or null when none is set.
 * @param deleteFailed a flag and not a `DomainError`, because the screen has one sentence for every
 *   failure. See `profile_delete_account_failed` in `strings.xml` for the reason.
 */
data class UserSettingsUiState(
    val email: String = "",
    val hasPassword: Boolean = false,
    val hasGoogle: Boolean = false,
    val name: String = "",
    val savedName: String? = null,
    val savingName: Boolean = false,
    val nameError: NameError? = null,
    val deleting: Boolean = false,
    val deleteFailed: Boolean = false,
) {
    /** Save is on only when the field differs from the saved name. Spaces at the ends do not count. */
    val canSaveName: Boolean get() = !savingName && !deleting && name.trim() != savedName.orEmpty()
}

sealed interface UserSettingsEvent {
    /** The host shows a short message. The screen stays. */
    data object NameSaved : UserSettingsEvent
}

/**
 * User settings: the display name, the email, the sign-in method, Sign out and Delete account.
 *
 * This ViewModel sends no event when the session ends. `RemnaSessionGate` watches the session and
 * replaces every screen of the app with the Sign in screen, so there is nothing to navigate from
 * here.
 */
@HiltViewModel
class UserSettingsViewModel
@Inject
constructor(private val auth: AuthRepository) : ViewModel() {

    // Read once. This screen exists only while a session exists, and only this screen changes the
    // name. Following the flow would show an empty email for one frame at sign-out.
    private val _uiState = MutableStateFlow(
        auth.user.value.let { user ->
            UserSettingsUiState(
                email = user?.email.orEmpty(),
                hasPassword = user?.hasPassword == true,
                hasGoogle = user?.hasGoogle == true,
                name = user?.displayName.orEmpty(),
                savedName = user?.displayName,
                deleting = auth.deletingAccount.value,
            )
        },
    )
    val uiState: StateFlow<UserSettingsUiState> = _uiState.asStateFlow()

    private val _events = Channel<UserSettingsEvent>(capacity = Channel.BUFFERED)
    val events: Flow<UserSettingsEvent> = _events.receiveAsFlow()

    init {
        // A delete continues in the repository when its screen is gone. This screen can open
        // while that delete still runs. Its actions stay disabled, and it shows the failure if
        // the delete fails. After a success the value stays true, so nothing changes here.
        if (_uiState.value.deleting) {
            viewModelScope.launch {
                auth.deletingAccount.first { deleting -> !deleting }
                _uiState.update { it.copy(deleting = false, deleteFailed = true) }
            }
        }
    }

    fun onNameChange(name: String) = _uiState.update { it.copy(name = name, nameError = null) }

    /**
     * `PATCH /me`. An empty field removes the name. Spaces at the ends are cut before the length
     * is checked, as the server does.
     */
    fun saveName() {
        val state = _uiState.value
        if (!state.canSaveName) return
        val name = state.name.trim()
        if (name.length > MAX_DISPLAY_NAME_CHARS) {
            _uiState.update { it.copy(nameError = NameError.TooLong) }
            return
        }
        _uiState.update { it.copy(savingName = true, nameError = null) }
        viewModelScope.launch {
            when (val result = auth.updateDisplayName(name.ifEmpty { null })) {
                is AppResult.Success -> {
                    val saved = result.data.displayName
                    _uiState.update { it.copy(savingName = false, name = saved.orEmpty(), savedName = saved) }
                    _events.send(UserSettingsEvent.NameSaved)
                }

                is AppResult.Failure ->
                    _uiState.update { it.copy(savingName = false, nameError = result.error.toNameError()) }
            }
        }
    }

    /** `POST /auth/logout`, then the local session is gone either way. */
    fun signOut() {
        viewModelScope.launch { auth.logOut() }
    }

    /**
     * `DELETE /me`. The screen calls this only after the user confirmed in the dialog.
     *
     * A success changes nothing here: the session is gone, so the Sign in screen opens.
     * `deleting` stays true, so no action is enabled again before this screen leaves.
     */
    fun deleteAccount() {
        if (_uiState.value.deleting) return
        _uiState.update { it.copy(deleting = true, deleteFailed = false) }
        viewModelScope.launch {
            if (auth.deleteAccount() is AppResult.Failure) {
                _uiState.update { it.copy(deleting = false, deleteFailed = true) }
            }
        }
    }
}

/** Only `INVALID_DISPLAY_NAME` is the server refusing the name. Any other failure can work on a second try. */
private fun DomainError.toNameError(): NameError {
    val api = this as? DomainError.Api
    return if (api != null && api.code == AuthErrorCodes.INVALID_DISPLAY_NAME) {
        NameError.Refused(api.fieldErrors[AuthFields.DISPLAY_NAME] ?: api.message)
    } else {
        NameError.Failed
    }
}
