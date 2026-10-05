package com.dong.remna.core.data.auth

import kotlinx.serialization.Serializable

@Serializable
data class EmailBody(val email: String)

@Serializable
data class PasswordBody(val email: String, val password: String)

@Serializable
data class EmailCodeBody(val email: String, val code: String)

@Serializable
data class CodeRequestBody(val email: String, val purpose: String)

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

@Serializable
data class AuthUserDto(val id: String, val email: String, val hasPassword: Boolean, val hasGoogle: Boolean)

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
