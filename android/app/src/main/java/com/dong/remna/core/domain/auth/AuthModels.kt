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
