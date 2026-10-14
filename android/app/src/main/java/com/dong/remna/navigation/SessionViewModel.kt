package com.dong.remna.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.domain.analysis.AnalysisFlowRepository
import com.dong.remna.core.domain.auth.AuthRepository
import com.dong.remna.core.domain.auth.AuthUser
import com.dong.remna.core.domain.library.SavedItemsRepository
import com.dong.remna.core.domain.usage.UsageRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** What the session gate shows. See [RemnaSessionGate]. */
sealed interface SessionState {
    /** The stored session has not been read yet. */
    data object Loading : SessionState

    data object SignedOut : SessionState

    data class SignedIn(val userId: String) : SessionState
}

/**
 * The session as the gate needs it, and the one place that deletes a user's local data when their
 * session ends.
 *
 * The delete is here and not in `AuthRepository.logOut()` for two reasons:
 *
 * - A session also ends when the server rejects the refresh token. No screen calls `logOut()`
 *   then.
 * - The product repositories use the network client, and the network client reads the access
 *   token from the auth repository. A call from the auth repository to them would be a cycle.
 */
@HiltViewModel
class SessionViewModel
@Inject
constructor(
    auth: AuthRepository,
    private val savedItems: SavedItemsRepository,
    private val flowRepository: AnalysisFlowRepository,
    private val usage: UsageRepository,
) : ViewModel() {

    /**
     * `onEach` runs before the value is published, and the next value waits for it. So the old
     * user's data is gone before [SessionState.SignedIn] of the next user can arrive.
     *
     * Started eagerly, not while subscribed: deleting data is not UI work, and it must also
     * happen when the session ends while the app is in the background.
     */
    val state: StateFlow<SessionState> = combine(auth.restored, auth.user, ::sessionStateOf)
        .distinctUntilChanged()
        .onEach { state -> if (endsTheLastSession(state)) deleteLocalUserData() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, SessionState.Loading)

    /** The user of the last [SessionState.SignedIn] this ViewModel saw. */
    private var lastUserId: String? = null

    /**
     * True for signed out, and also for a different user with no signed-out state in between.
     *
     * `auth.user` is a `StateFlow`, and a `StateFlow` keeps only its newest value. When user A
     * signs out and user B signs in before this collector runs, it sees A and then B, never null.
     */
    private fun endsTheLastSession(state: SessionState): Boolean = when (state) {
        SessionState.Loading -> false

        SessionState.SignedOut -> {
            // The data is deleted now, so the next user does not have to delete it again.
            lastUserId = null
            true
        }

        is SessionState.SignedIn -> {
            val changed = lastUserId != null && lastUserId != state.userId
            lastUserId = state.userId
            changed
        }
    }

    /**
     * The library list and the scan usage in memory, and the draft in DataStore with its cached
     * screenshot.
     *
     * It also runs on a start with no session. There is nothing to delete then, unless the
     * session ended while the app was not running, and that case needs it.
     */
    private suspend fun deleteLocalUserData() {
        savedItems.clear()
        usage.clear()
        flowRepository.discardLocal()
    }
}

private fun sessionStateOf(restored: Boolean, user: AuthUser?): SessionState = when {
    !restored -> SessionState.Loading
    user == null -> SessionState.SignedOut
    else -> SessionState.SignedIn(user.id)
}
