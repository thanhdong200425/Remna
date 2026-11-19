package com.dong.remna.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.dong.remna.R
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.common.RetryWait
import com.dong.remna.core.common.retryWait
import com.dong.remna.core.domain.ApiErrorCodes
import com.dong.remna.core.domain.auth.AuthErrorCodes

/**
 * The one place a [DomainError] becomes words on screen.
 *
 * It is a composable rather than something the ViewModel does, so no ViewModel has to hold a
 * `Context` to produce a sentence, and the same failure reads the same way on every screen.
 *
 * [DomainError.Api] is answered with the app's own string when the code is a known one, so the
 * sentence follows the app language. The English strings are the server's messages, word for word.
 * Any other code shows the backend's own `message`, which is written for users.
 * `UNSUPPORTED_SCREENSHOT` and `UNREADABLE_SCREENSHOT` keep the reason the AI wrote, unless it is
 * the server's English fallback.
 */
@Composable
fun domainErrorMessage(error: DomainError): String = when (error) {
    DomainError.Network -> stringResource(R.string.error_offline)
    DomainError.Unreachable -> stringResource(R.string.error_unreachable)
    DomainError.UnsupportedScreenshotType -> stringResource(R.string.error_unsupported_type)
    DomainError.ScreenshotCopyFailed -> stringResource(R.string.error_copy_failed)
    DomainError.CalendarPermissionRequired -> stringResource(R.string.error_calendar_permission)
    DomainError.NoWritableCalendar -> stringResource(R.string.error_no_writable_calendar)
    DomainError.CalendarWriteFailed -> stringResource(R.string.error_calendar_write_failed)
    DomainError.DraftExpiredWithEvent -> stringResource(R.string.error_draft_expired_with_event)
    DomainError.DraftExpiredEventLeft -> stringResource(R.string.error_draft_expired_event_left)
    DomainError.GoogleSignInNotConfigured -> stringResource(R.string.auth_google_not_configured)
    DomainError.AnkiUnavailable -> stringResource(R.string.error_anki_unavailable)
    DomainError.AnkiDeckMissing -> stringResource(R.string.error_anki_deck_missing)
    DomainError.AnkiWriteFailed -> stringResource(R.string.error_anki_write_failed)
    DomainError.NoAppForHandOff -> stringResource(R.string.error_no_app_for_hand_off)
    DomainError.BillingUnavailable -> stringResource(R.string.paywall_unavailable)
    DomainError.PurchaseCancelled -> stringResource(R.string.paywall_cancelled)
    DomainError.PurchasePending -> stringResource(R.string.paywall_pending)
    is DomainError.Api -> apiErrorMessage(error)
    is DomainError.Unknown -> stringResource(R.string.error_unknown)
}

/**
 * The same as [domainErrorMessage], for a failed word lookup (`POST /analyses/{id}/selection`).
 *
 * The server uses `ANALYSIS_TIMEOUT` and `ANALYSIS_UNAVAILABLE` for a screenshot and for a word,
 * with a different sentence for each. Only the screen knows which one it asked for.
 */
@Composable
fun wordLookupErrorMessage(error: DomainError): String = when ((error as? DomainError.Api)?.code) {
    ApiErrorCodes.ANALYSIS_TIMEOUT -> stringResource(R.string.api_error_analysis_timeout_word)
    ApiErrorCodes.ANALYSIS_UNAVAILABLE -> stringResource(R.string.api_error_analysis_unavailable_word)
    else -> domainErrorMessage(error)
}

/**
 * The server's sentence for the first of [fields] that has one, or else [domainErrorMessage].
 *
 * The field sentences come from the server's `fieldErrors` and show as they are.
 */
@Composable
fun DomainError.Api.fieldOrErrorMessage(vararg fields: String): String =
    fields.firstNotNullOfOrNull { fieldErrors[it] } ?: domainErrorMessage(this)

@Composable
private fun apiErrorMessage(error: DomainError.Api): String = when (error.code) {
    AuthErrorCodes.RATE_LIMITED -> rateLimitedMessage(error.retryAfterSeconds)

    AuthErrorCodes.INVALID_CREDENTIALS -> stringResource(R.string.auth_error_invalid_credentials)

    AuthErrorCodes.INVALID_CODE -> stringResource(R.string.auth_error_invalid_code)

    AuthErrorCodes.GOOGLE_TOKEN_INVALID -> stringResource(R.string.auth_error_google)

    AuthErrorCodes.WEAK_PASSWORD -> stringResource(R.string.api_error_weak_password)

    AuthErrorCodes.AUTH_UNAVAILABLE -> stringResource(R.string.api_error_auth_unavailable)

    ApiErrorCodes.SCAN_LIMIT_REACHED -> stringResource(R.string.api_error_scan_limit)

    ApiErrorCodes.SAMPLE_LIMIT_REACHED -> stringResource(R.string.api_error_sample_limit)

    ApiErrorCodes.WORD_LOOKUP_LIMIT_REACHED -> stringResource(R.string.api_error_word_lookup_limit)

    ApiErrorCodes.ANALYSIS_TIMEOUT -> stringResource(R.string.api_error_analysis_timeout)

    ApiErrorCodes.ANALYSIS_UNAVAILABLE -> stringResource(R.string.api_error_analysis_unavailable)

    ApiErrorCodes.ANALYSIS_NOT_FOUND -> stringResource(R.string.api_error_analysis_not_found)

    // For these two the AI writes a reason for this one screenshot, in the app language. Only the
    // server's English fallback, sent when the AI wrote none, is replaced with the app string.
    ApiErrorCodes.UNSUPPORTED_SCREENSHOT, ApiErrorCodes.UNREADABLE_SCREENSHOT ->
        if (error.message == NOTHING_TO_SAVE_FALLBACK) {
            stringResource(R.string.api_error_unreadable_screenshot)
        } else {
            error.message
        }

    ApiErrorCodes.SCREENSHOT_TOO_LARGE -> stringResource(R.string.api_error_screenshot_too_large)

    ApiErrorCodes.SCREENSHOT_TOO_MANY_PIXELS -> stringResource(R.string.api_error_screenshot_too_many_pixels)

    ApiErrorCodes.INVALID_SCREENSHOT -> stringResource(R.string.api_error_invalid_screenshot)

    ApiErrorCodes.KIND_NOT_FOUND -> stringResource(R.string.api_error_kind_not_found)

    ApiErrorCodes.KIND_SWITCH_IN_PROGRESS -> stringResource(R.string.api_error_kind_switch_in_progress)

    ApiErrorCodes.TERM_NOT_DEFINABLE -> stringResource(R.string.api_error_term_not_definable)

    ApiErrorCodes.INVALID_TERM -> stringResource(R.string.api_error_invalid_term)

    ApiErrorCodes.ITEM_ALREADY_CONFIRMED -> stringResource(R.string.api_error_item_already_confirmed)

    // Every unknown code: the server's own message.
    else -> error.message
}

/** `analysis.service.ts` sends this when the AI gave no `unsupportedMessage`. */
private const val NOTHING_TO_SAVE_FALLBACK = "Remnas found nothing to save in this screenshot."

@Composable
private fun rateLimitedMessage(retryAfterSeconds: Long?): String = when (val wait = retryWait(retryAfterSeconds)) {
    is RetryWait.Seconds -> pluralStringResource(
        R.plurals.auth_error_rate_limited_seconds,
        wait.seconds,
        wait.seconds,
    )

    is RetryWait.Minutes -> pluralStringResource(
        R.plurals.auth_error_rate_limited_minutes,
        wait.minutes,
        wait.minutes,
    )
}
