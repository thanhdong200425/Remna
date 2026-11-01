package com.dong.remna.core.domain.auth

import com.dong.remna.core.common.AppResult
import kotlinx.coroutines.flow.StateFlow

/**
 * Email, email-code, and Google sign-in, plus the session those create.
 *
 * Product routes are not called from here. The network layer adds the access token to them.
 */
interface AuthRepository {
    /**
     * Null until a session exists. The Profile tab reads [AuthUser.email] and
     * [AuthUser.displayName] from this.
     */
    val user: StateFlow<AuthUser?>

    /**
     * The stored-session read. A failure keeps the launch gate closed without signing out or
     * deleting local data. [restoreSession] retries a failed read.
     */
    val restoration: StateFlow<SessionRestoration>

    /**
     * A message the next screen shows once, then calls [consumePendingNotice].
     *
     * Set before [user] changes, so the screen that opens already sees it. In memory only.
     * [AuthNotice.AccountCreated] is an email sign-up, or a Google sign-in with `isNewUser`.
     * [AuthNotice.SignedOut] is only [logOut], and only when a session was actually ended.
     * [AuthNotice.AccountDeleted] is only a successful [deleteAccount]. A rejected refresh
     * token sets nothing. The next session replaces whatever is here.
     */
    val pendingNotice: StateFlow<AuthNotice?>

    /**
     * True while [deleteAccount] runs. It goes back to false when the request failed. After a
     * success it stays true until the next sign-in, so no screen shows the delete as finished
     * and possible again.
     *
     * It is here and not in a ViewModel, because the request continues when the screen that
     * started it is gone. A screen that opens during the request reads it to keep its actions
     * disabled. It is kept in memory only.
     */
    val deletingAccount: StateFlow<Boolean>

    /**
     * Called from [android.app.Application.onCreate]. If a refresh token is stored, refreshes
     * once to restore the access token. A failure other than `INVALID_REFRESH_TOKEN` keeps the
     * stored token; that code deletes it.
     * Also called by the launch gate's retry action after a read failure. Calls while a restore
     * is running or after a successful read do nothing.
     */
    fun restoreSession()

    suspend fun checkEmail(email: String): AppResult<EmailNext>

    suspend fun signUp(email: String, password: String): AppResult<CodeSent>

    /**
     * The account exists only after this succeeds. [password] is saved with Credential Manager.
     * [pendingNotice] is then [AuthNotice.AccountCreated], before [user] is set.
     */
    suspend fun verifySignUp(email: String, code: String, password: String): AppResult<AuthUser>

    /** Saves [password] with Credential Manager after a successful session. */
    suspend fun logIn(email: String, password: String): AppResult<AuthUser>

    suspend fun requestCode(email: String, purpose: CodePurpose): AppResult<CodeSent>

    suspend fun logInWithCode(email: String, code: String): AppResult<AuthUser>

    /**
     * Sends the code the app kept locally, together with [newPassword].
     * `INVALID_CODE` means the caller should return to the code screen.
     */
    suspend fun resetPassword(email: String, code: String, newPassword: String): AppResult<AuthUser>

    /**
     * `POST /auth/google`. When the response has `isNewUser`, [pendingNotice] is
     * [AuthNotice.AccountCreated] before [user] is set. An existing Google user sets no notice.
     */
    suspend fun signInWithGoogle(idToken: String): AppResult<AuthUser>

    /**
     * Drops [pendingNotice] when it is still [notice]. A newer notice is left alone, so a toast
     * that has already been replaced is not cleared by the screen that showed the old one.
     */
    fun consumePendingNotice(notice: AuthNotice)

    /**
     * `POST /auth/logout` is idempotent. The local session is deleted first, so [user] becomes
     * null before the server answers, and also when it never answers.
     *
     * When a session was ended, [pendingNotice] is [AuthNotice.SignedOut] before [user] becomes
     * null. A rejected refresh token does not call this, and does not set that notice.
     *
     * The request does not stop when the caller is cancelled.
     */
    suspend fun logOut(): AppResult<Unit>

    /**
     * `GET /me`, with the 401 rule: `UNAUTHENTICATED` refreshes once and retries once.
     * Nothing in the UI calls this yet. [deleteAccount] uses the same rule.
     */
    suspend fun me(): AppResult<AuthUser>

    /**
     * `DELETE /me`, with the same 401 rule as [me]. On success the local session is deleted too,
     * so [user] becomes null.
     *
     * A failure keeps the session, and the caller can call again. When an earlier call already
     * deleted the account and only its answer was lost, the server rejects the session of the
     * next call, and the user is signed out.
     *
     * The request does not stop when the caller is cancelled. Only one runs at a time: a call
     * while [deletingAccount] is true sends nothing and returns a failure.
     */
    suspend fun deleteAccount(): AppResult<Unit>

    /**
     * `PATCH /me`, with the same 401 rule as [me]. [name] is 1 to [MAX_DISPLAY_NAME_CHARS]
     * characters, or null to remove the name. On success [user] has the new name, and the stored
     * session too.
     *
     * A name the server refuses is `INVALID_DISPLAY_NAME` with `fieldErrors.displayName`.
     */
    suspend fun updateDisplayName(name: String?): AppResult<AuthUser>
}
