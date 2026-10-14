package com.dong.remna.core.domain.auth

/**
 * Machine-readable `code` values from `nestjs-backend/docs/auth-contract.md`.
 *
 * Matched in one place in the network layer (the HTTP envelope) and again when a screen needs
 * the app's own sentence for a code. The server's `message` is not the copy the user approved.
 */
object AuthErrorCodes {
    const val INVALID_AUTH_REQUEST = "INVALID_AUTH_REQUEST"
    const val WEAK_PASSWORD = "WEAK_PASSWORD"
    const val INVALID_CODE = "INVALID_CODE"
    const val INVALID_CREDENTIALS = "INVALID_CREDENTIALS"
    const val GOOGLE_TOKEN_INVALID = "GOOGLE_TOKEN_INVALID"
    const val UNAUTHENTICATED = "UNAUTHENTICATED"
    const val INVALID_REFRESH_TOKEN = "INVALID_REFRESH_TOKEN"
    const val EMAIL_TAKEN = "EMAIL_TAKEN"
    const val RATE_LIMITED = "RATE_LIMITED"
    const val EMAIL_LIMIT_REACHED = "EMAIL_LIMIT_REACHED"
    const val AUTH_UNAVAILABLE = "AUTH_UNAVAILABLE"
    const val INVALID_DISPLAY_NAME = "INVALID_DISPLAY_NAME"
}

/** JSON names the auth error envelope uses for [com.dong.remna.core.common.DomainError.Api.fieldErrors]. */
object AuthFields {
    const val EMAIL = "email"
    const val PASSWORD = "password"
    const val NEW_PASSWORD = "newPassword"
    const val DISPLAY_NAME = "displayName"
}
