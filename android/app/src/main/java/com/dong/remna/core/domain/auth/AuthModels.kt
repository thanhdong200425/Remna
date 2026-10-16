package com.dong.remna.core.domain.auth

import kotlinx.serialization.Serializable

/**
 * The signed-in person, as `GET /me` and every session body describe them.
 *
 * No tokens live here. The access token stays in memory inside the repository, and the refresh
 * token is encrypted before it is written.
 *
 * [displayName] is the optional name the user set in User settings: 1 to
 * [MAX_DISPLAY_NAME_CHARS] characters, or null when it is not set.
 */
data class AuthUser(
    val id: String,
    val email: String,
    val hasPassword: Boolean,
    val hasGoogle: Boolean,
    val displayName: String? = null,
)

/** The longest display name `PATCH /me` takes. The server has the same limit. */
const val MAX_DISPLAY_NAME_CHARS = 50

/**
 * One message for the screen that opens when a session starts or ends.
 *
 * Kept in memory only, on [AuthRepository.pendingNotice]. The screen that shows it calls
 * [AuthRepository.consumePendingNotice]. It is not shown again after that, including after a
 * rotation. The next session replaces it.
 *
 * Google's `isNewUser` is not stored on [AuthUser]. The repository turns a true value into
 * [AccountCreated] and drops the flag. [AuthUser] is what gets written to disk, and this is not
 * a property of the person.
 */
enum class AuthNotice {
    /** Email sign-up, or a Google sign-in whose response has `isNewUser`. Shown once over Home. */
    AccountCreated,

    /** The user tapped Sign out. Shown once on the Sign in screen. */
    SignedOut,

    /** `DELETE /me` returned 204. Shown once on the Sign in screen. */
    AccountDeleted,
}

/**
 * What `POST /auth/email/check` answers with. The server chooses the next screen; the user does
 * not pick "Log in" or "Sign up".
 */
enum class EmailNext {
    Password,
    Google,
    Signup,
}

/**
 * Why a 6-digit code was sent.
 *
 * [Signup] is not a `POST /auth/code` purpose. A sign-up code is resent by calling
 * `POST /auth/signup` again with the same body. [Login] and [PasswordReset] are the two values
 * that endpoint accepts.
 */
@Serializable
enum class CodePurpose {
    Signup,
    Login,
    PasswordReset,
}

/** `202` from `POST /auth/signup` and `POST /auth/code`. The countdown starts at this many seconds. */
data class CodeSent(val resendAfterSeconds: Int)

/**
 * The refresh token plus the user, which is what DataStore is allowed to hold.
 *
 * The access token is deliberately absent: it lives for 15 minutes and is kept in memory only.
 */
data class StoredAuthSession(val refreshToken: String, val user: AuthUser)
