package com.dong.remna.core.domain

/**
 * Machine-readable `code` values of the product API (analysis, usage, vocabulary), from
 * the `nestjs-backend` sources. The auth codes are in [com.dong.remna.core.domain.auth.AuthErrorCodes].
 *
 * The screens match on these to show the app's own sentence in the app language. The server's
 * `message` is in English only.
 */
object ApiErrorCodes {
    const val SCAN_LIMIT_REACHED = "SCAN_LIMIT_REACHED"
    const val SAMPLE_LIMIT_REACHED = "SAMPLE_LIMIT_REACHED"
    const val WORD_LOOKUP_LIMIT_REACHED = "WORD_LOOKUP_LIMIT_REACHED"
    const val ANALYSIS_TIMEOUT = "ANALYSIS_TIMEOUT"
    const val ANALYSIS_UNAVAILABLE = "ANALYSIS_UNAVAILABLE"
    const val ANALYSIS_NOT_FOUND = "ANALYSIS_NOT_FOUND"

    /** The AI writes the message of this one, so the app shows it as it is. */
    const val UNSUPPORTED_SCREENSHOT = "UNSUPPORTED_SCREENSHOT"
    const val UNREADABLE_SCREENSHOT = "UNREADABLE_SCREENSHOT"
    const val SCREENSHOT_TOO_LARGE = "SCREENSHOT_TOO_LARGE"
    const val SCREENSHOT_TOO_MANY_PIXELS = "SCREENSHOT_TOO_MANY_PIXELS"
    const val INVALID_SCREENSHOT = "INVALID_SCREENSHOT"
    const val KIND_NOT_FOUND = "KIND_NOT_FOUND"
    const val KIND_SWITCH_IN_PROGRESS = "KIND_SWITCH_IN_PROGRESS"
    const val TERM_NOT_DEFINABLE = "TERM_NOT_DEFINABLE"
    const val INVALID_TERM = "INVALID_TERM"
    const val ITEM_ALREADY_CONFIRMED = "ITEM_ALREADY_CONFIRMED"
}
