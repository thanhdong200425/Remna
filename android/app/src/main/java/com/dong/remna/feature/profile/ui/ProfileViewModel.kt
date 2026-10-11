package com.dong.remna.feature.profile.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.domain.auth.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * [deleteFailed] is a flag and not a `DomainError`, because the screen has one sentence for every
 * failure. See `profile_delete_account_failed` in `strings.xml` for the reason.
 */
data class ProfileUiState(val email: String = "", val deleting: Boolean = false, val deleteFailed: Boolean = false)

/**
 * The Profile tab: the email, Sign out and Delete account.
 *
 * This ViewModel sends no event when the session ends. `RemnaSessionGate` watches the session and
 * replaces every screen of the app with the Sign in screen, so there is nothing to navigate from
 * here.
 */
@HiltViewModel
class ProfileViewModel
@Inject
constructor(private val auth: AuthRepository) : ViewModel() {

    // Read once. This screen exists only while a session exists, and the email of a session does
    // not change. Following the flow would show an empty email for one frame at sign-out.
    private val _uiState = MutableStateFlow(ProfileUiState(email = auth.user.value?.email.orEmpty()))
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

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
