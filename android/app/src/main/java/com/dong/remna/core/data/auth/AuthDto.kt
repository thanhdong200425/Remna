package com.dong.remna.core.data.auth

import kotlinx.serialization.Serializable

@Serializable
data class EmailBody(val email: String)

/** The body of `POST /auth/login`. Sign up has its own body, with the language. */
@Serializable
data class PasswordBody(val email: String, val password: String)

/**
 * The body of `POST /auth/signup`. [language] is the app language, `"en"` or `"vi"`: the email with
 * the code is written in it.
 */
@Serializable
data class SignUpBody(val email: String, val password: String, val language: String)

@Serializable
data class EmailCodeBody(val email: String, val code: String)

/** The body of `POST /auth/code`. [language] is the language of the email, `"en"` or `"vi"`. */
@Serializable
data class CodeRequestBody(val email: String, val purpose: String, val language: String)

@Serializable
data class PasswordResetBody(val email: String, val code: String, val newPassword: String)

@Serializable
data class GoogleBody(val idToken: String)

@Serializable
data class RefreshBody(val refreshToken: String)

@Serializable
data class EmailCheckDto(val next: String)

@Serializable
data class CodeSentDto(val resendAfterSeconds: Int)

/** The body of `PATCH /me`. A null [displayName] removes the name, so the key is always sent. */
@Serializable
data class UpdateProfileBody(val displayName: String?)

/**
 * [displayName] has a default, so a session that an older version of the app stored still loads:
 * that JSON has no such key.
 */
@Serializable
data class AuthUserDto(
    val id: String,
    val email: String,
    val hasPassword: Boolean,
    val hasGoogle: Boolean,
    val displayName: String? = null,
)

/**
 * Session body from the auth contract. [isNewUser] is only present on `POST /auth/google`; other
 * session responses omit it, so it defaults to false.
 */
@Serializable
data class SessionDto(
    val accessToken: String,
    val accessTokenExpiresIn: Int,
    val refreshToken: String,
    val refreshTokenExpiresIn: Int,
    val user: AuthUserDto,
    val isNewUser: Boolean = false,
)

/** What the encrypted DataStore value decodes to. No access token. */
@Serializable
data class StoredAuthSessionDto(val refreshToken: String, val user: AuthUserDto)
