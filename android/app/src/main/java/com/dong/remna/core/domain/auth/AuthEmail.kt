package com.dong.remna.core.domain.auth

/** The contract trims and lowercases. Dots and `+tags` stay. */
fun normalizeEmail(email: String): String = email.trim().lowercase()
