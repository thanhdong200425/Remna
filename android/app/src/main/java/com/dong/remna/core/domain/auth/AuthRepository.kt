package com.dong.remna.core.domain.auth

import com.dong.remna.core.common.AppResult
import kotlinx.coroutines.flow.StateFlow

/**
 * Email, email-code, and Google sign-in, plus the session those create.
 *
 * Product routes (analyses, calendar items, vocabulary items) are not called from here and must
 * not receive an access token. Ownership of that data is a later step.
 */
interface AuthRepository {
    /** Null until a session exists. Home reads [AuthUser.email] from this. */
    val user: StateFlow<AuthUser?>

    /**
     * True once the process has read the stored session, so Home can show Sign in or the email
     * without flashing the wrong one while DataStore opens.
     */
    val restored: StateFlow<Boolean>

    /**
     * Called from [android.app.Application.onCreate]. If a refresh token is stored, refreshes
     * once to restore the access token. A failure other than `INVALID_REFRESH_TOKEN` keeps the
     * stored token; that code deletes it.
     */
    fun restoreSession()

    suspend fun checkEmail(email: String): AppResult<EmailNext>

    suspend fun signUp(email: String, password: String): AppResult<CodeSent>

    /** The account exists only after this succeeds. [password] is saved with Credential Manager. */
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

    suspend fun signInWithGoogle(idToken: String): AppResult<AuthUser>

    /**
     * `POST /auth/logout` is idempotent. Tokens are deleted locally whether or not the server
     * answers.
     */
    suspend fun logOut(): AppResult<Unit>

    /**
     * `GET /me`, with the 401 rule: `UNAUTHENTICATED` refreshes once and retries once.
     * Nothing in the UI calls this yet; it is the only product-adjacent route that sends a bearer
     * token, so the retry rule has to live on a real call.
     */
    suspend fun me(): AppResult<AuthUser>
}
