package com.dong.remna.core.testing

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.auth.AuthNotice
import com.dong.remna.core.domain.auth.AuthRepository
import com.dong.remna.core.domain.auth.AuthUser
import com.dong.remna.core.domain.auth.CodePurpose
import com.dong.remna.core.domain.auth.CodeSent
import com.dong.remna.core.domain.auth.EmailNext
import com.dong.remna.core.domain.auth.SessionRestoration
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Scripted [AuthRepository] for ViewModels. The real repository is tested against [FakeAuthApi]. */
class FakeAuthRepository : AuthRepository {
    private val users = MutableStateFlow<AuthUser?>(null)
    override val user: StateFlow<AuthUser?> = users.asStateFlow()

    private val restorationState = MutableStateFlow(SessionRestoration.Ready)
    override val restoration: StateFlow<SessionRestoration> = restorationState.asStateFlow()

    private val pendingNoticeFlag = MutableStateFlow<AuthNotice?>(null)
    override val pendingNotice: StateFlow<AuthNotice?> = pendingNoticeFlag.asStateFlow()

    /** When true, a successful [signInWithGoogle] leaves [AuthNotice.AccountCreated]. */
    var googleIsNewUser: Boolean = false

    private val deletingAccountFlag = MutableStateFlow(false)
    override val deletingAccount: StateFlow<Boolean> = deletingAccountFlag.asStateFlow()

    var checkResult: AppResult<EmailNext> = AppResult.Success(EmailNext.Password)
    var signUpResult: AppResult<CodeSent> = AppResult.Success(CodeSent(60))
    var verifyResult: AppResult<AuthUser> = AppResult.Success(AuthFixtures.user)
    var loginResult: AppResult<AuthUser> = AppResult.Success(AuthFixtures.user)
    var requestCodeResult: AppResult<CodeSent> = AppResult.Success(CodeSent(60))
    var codeLoginResult: AppResult<AuthUser> = AppResult.Success(AuthFixtures.user)
    var resetResult: AppResult<AuthUser> = AppResult.Success(AuthFixtures.user)
    var googleResult: AppResult<AuthUser> = AppResult.Success(AuthFixtures.user)
    var deleteAccountResult: AppResult<Unit> = AppResult.Success(Unit)

    /** Null means success: the signed-in user with the new name, as the server answers. */
    var updateDisplayNameFailure: DomainError? = null

    /** Holds [deleteAccount] open, so a test can look at the screen while the request runs. */
    var deleteAccountGate: CompletableDeferred<Unit>? = null

    val checkedEmails = mutableListOf<String>()
    val logins = mutableListOf<Pair<String, String>>()
    val signUps = mutableListOf<Pair<String, String>>()
    val verifyCalls = mutableListOf<Pair<String, String>>()
    val codeRequests = mutableListOf<Pair<String, CodePurpose>>()
    val codeLogins = mutableListOf<Pair<String, String>>()
    val resets = mutableListOf<Triple<String, String, String>>()
    val googleTokens = mutableListOf<String>()
    var signOuts = 0

    /** Every name [updateDisplayName] was asked to save, newest last. Null removes the name. */
    val savedDisplayNames = mutableListOf<String?>()
    var deleteAccountCalls = 0
    var restoreCalls = 0

    fun setUser(user: AuthUser?) {
        users.value = user
    }

    fun setRestored(restored: Boolean) {
        restorationState.value = if (restored) SessionRestoration.Ready else SessionRestoration.Loading
    }

    fun setRestoration(state: SessionRestoration) {
        restorationState.value = state
    }

    fun setPendingNotice(notice: AuthNotice?) {
        pendingNoticeFlag.value = notice
    }

    override fun consumePendingNotice(notice: AuthNotice) {
        pendingNoticeFlag.compareAndSet(notice, null)
    }

    /** For a delete that another screen started. */
    fun setDeletingAccount(deleting: Boolean) {
        deletingAccountFlag.value = deleting
    }

    override fun restoreSession() {
        restoreCalls++
    }

    override suspend fun checkEmail(email: String): AppResult<EmailNext> {
        checkedEmails += email
        return checkResult
    }

    override suspend fun signUp(email: String, password: String): AppResult<CodeSent> {
        signUps += email to password
        return signUpResult
    }

    override suspend fun verifySignUp(email: String, code: String, password: String): AppResult<AuthUser> {
        verifyCalls += email to code
        return verifyResult.also {
            if (it is AppResult.Success) {
                pendingNoticeFlag.value = AuthNotice.AccountCreated
                users.value = it.data
            }
        }
    }

    override suspend fun logIn(email: String, password: String): AppResult<AuthUser> {
        logins += email to password
        return loginResult.also {
            if (it is AppResult.Success) {
                pendingNoticeFlag.value = null
                users.value = it.data
            }
        }
    }

    override suspend fun requestCode(email: String, purpose: CodePurpose): AppResult<CodeSent> {
        codeRequests += email to purpose
        return requestCodeResult
    }

    override suspend fun logInWithCode(email: String, code: String): AppResult<AuthUser> {
        codeLogins += email to code
        return codeLoginResult.also {
            if (it is AppResult.Success) {
                pendingNoticeFlag.value = null
                users.value = it.data
            }
        }
    }

    override suspend fun resetPassword(email: String, code: String, newPassword: String): AppResult<AuthUser> {
        resets += Triple(email, code, newPassword)
        return resetResult.also {
            if (it is AppResult.Success) {
                pendingNoticeFlag.value = null
                users.value = it.data
            }
        }
    }

    override suspend fun signInWithGoogle(idToken: String): AppResult<AuthUser> {
        googleTokens += idToken
        return googleResult.also {
            if (it is AppResult.Success) {
                pendingNoticeFlag.value = if (googleIsNewUser) AuthNotice.AccountCreated else null
                users.value = it.data
            }
        }
    }

    override suspend fun logOut(): AppResult<Unit> {
        signOuts++
        if (users.value != null) pendingNoticeFlag.value = AuthNotice.SignedOut
        users.value = null
        return AppResult.Success(Unit)
    }

    /** Like the real one: the flag goes off after a failure and stays on after a success. */
    override suspend fun deleteAccount(): AppResult<Unit> {
        deleteAccountCalls++
        deletingAccountFlag.value = true
        deleteAccountGate?.await()
        return deleteAccountResult.also {
            if (it is AppResult.Success) {
                pendingNoticeFlag.value = AuthNotice.AccountDeleted
                users.value = null
            } else {
                deletingAccountFlag.value = false
            }
        }
    }

    override suspend fun updateDisplayName(name: String?): AppResult<AuthUser> {
        savedDisplayNames += name
        updateDisplayNameFailure?.let { return AppResult.Failure(it) }
        val current = users.value ?: return AppResult.Failure(DomainError.Unknown(IllegalStateException("signed out")))
        return AppResult.Success(current.copy(displayName = name)).also { users.value = it.data }
    }

    override suspend fun me(): AppResult<AuthUser> {
        val current = users.value ?: return AppResult.Failure(DomainError.Unknown(IllegalStateException("signed out")))
        return AppResult.Success(current)
    }
}

object AuthFixtures {
    val user = AuthUser(
        id = "user_1",
        email = "an@example.com",
        hasPassword = true,
        hasGoogle = false,
    )
}
