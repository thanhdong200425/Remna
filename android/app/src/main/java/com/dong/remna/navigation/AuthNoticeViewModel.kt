package com.dong.remna.navigation

import androidx.lifecycle.ViewModel
import com.dong.remna.core.domain.auth.AuthNotice
import com.dong.remna.core.domain.auth.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/**
 * The one-shot auth notice for the signed-in app.
 *
 * The repository keeps it, because [RemnaSessionGate] replaces this display when the session
 * starts. Home reads [AuthNotice.AccountCreated] and consumes it. Sign out and delete belong to
 * the Sign in screen, so this display leaves those alone.
 */
@HiltViewModel
class AuthNoticeViewModel
@Inject
constructor(private val auth: AuthRepository) : ViewModel() {
    val notice: StateFlow<AuthNotice?> = auth.pendingNotice

    fun consume(notice: AuthNotice) = auth.consumePendingNotice(notice)
}
