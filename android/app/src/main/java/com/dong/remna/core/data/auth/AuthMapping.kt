package com.dong.remna.core.data.auth

import com.dong.remna.core.domain.auth.AuthUser
import com.dong.remna.core.domain.auth.CodePurpose
import com.dong.remna.core.domain.auth.CodeSent
import com.dong.remna.core.domain.auth.EmailNext
import com.dong.remna.core.domain.auth.StoredAuthSession

internal fun AuthUserDto.toDomain(): AuthUser = AuthUser(
    id = id,
    email = email,
    hasPassword = hasPassword,
    hasGoogle = hasGoogle,
    displayName = displayName,
)

internal fun AuthUser.toDto(): AuthUserDto = AuthUserDto(
    id = id,
    email = email,
    hasPassword = hasPassword,
    hasGoogle = hasGoogle,
    displayName = displayName,
)

internal fun StoredAuthSessionDto.toDomain(): StoredAuthSession = StoredAuthSession(
    refreshToken = refreshToken,
    user = user.toDomain(),
)

internal fun StoredAuthSession.toDto(): StoredAuthSessionDto = StoredAuthSessionDto(
    refreshToken = refreshToken,
    user = user.toDto(),
)

internal fun CodeSentDto.toDomain(): CodeSent = CodeSent(resendAfterSeconds = resendAfterSeconds)

/** The contract's three `next` values. Anything else is a contract break, not a screen. */
internal fun EmailCheckDto.toEmailNext(): EmailNext? = when (next) {
    "password" -> EmailNext.Password
    "google" -> EmailNext.Google
    "signup" -> EmailNext.Signup
    else -> null
}

internal fun CodePurpose.toWire(): String = when (this) {
    CodePurpose.Login -> "login"
    CodePurpose.PasswordReset -> "password_reset"
    CodePurpose.Signup -> error("Sign-up codes are resent with POST /auth/signup, not /auth/code")
}
