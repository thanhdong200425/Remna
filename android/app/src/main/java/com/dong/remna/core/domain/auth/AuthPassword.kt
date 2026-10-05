package com.dong.remna.core.domain.auth

import java.text.Normalizer

/** The shortest password the server accepts. Same value as `PASSWORD_MIN_LENGTH` in the backend. */
const val MIN_PASSWORD_LENGTH = 8

/**
 * True when [password] is long enough. Only used to colour a hint. The server still decides.
 *
 * The server counts code points after NFKC normalization, so an emoji counts as one character.
 * This counts the same way, so the hint does not turn green for a password the server rejects.
 */
fun hasMinimumPasswordLength(password: String): Boolean {
    val normalized = Normalizer.normalize(password, Normalizer.Form.NFKC)
    return normalized.codePointCount(0, normalized.length) >= MIN_PASSWORD_LENGTH
}
