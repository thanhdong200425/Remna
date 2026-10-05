package com.dong.remna.core.domain.auth

import kotlinx.coroutines.flow.Flow

/** A UUID created once and sent as `X-Remna-Device-Id` on every auth request. */
interface DeviceIdStore {
    suspend fun getOrCreate(): String
}

/**
 * The encrypted auth session. Implementations encrypt before writing; callers see plaintext
 * [StoredAuthSession] and never a ciphertext.
 */
interface AuthSessionStore {
    suspend fun read(): StoredAuthSession?

    suspend fun write(session: StoredAuthSession)

    suspend fun clear()
}

/**
 * The sign-up password, held in memory until the code is verified.
 *
 * Resend calls `POST /auth/signup` again with the same body, and Credential Manager needs the
 * password after verify because the password screen is already gone. It is not written to disk
 * and not put on the navigation back stack.
 */
interface SignUpPasswordStore {
    fun remember(email: String, password: String)

    fun passwordFor(email: String): String?

    fun clear()
}

/** Tells the code screen that `POST /auth/password/reset` answered `INVALID_CODE`. */
interface AuthCodeRejection {
    val invalidations: Flow<String>

    fun invalidate(email: String)
}

/** `CreatePasswordRequest` after a password sign-up, login, or reset. Failures must not undo the session. */
interface PasswordSaver {
    suspend fun save(email: String, password: String)
}

/** Credential Manager result. Cancellation is not an error: the user closed the sheet. */
sealed interface GoogleSignInResult {
    data class Token(val idToken: String) : GoogleSignInResult

    data object Cancelled : GoogleSignInResult

    data object NotConfigured : GoogleSignInResult

    /** Play services failed, or no Google account could be chosen. */
    data object Failed : GoogleSignInResult
}

/**
 * `GetSignInWithGoogleOption` / `GetGoogleIdOption` with the web client id from BuildConfig.
 * An empty client id answers [GoogleSignInResult.NotConfigured] and does not call Play services.
 */
interface GoogleSignIn {
    suspend fun request(): GoogleSignInResult
}
