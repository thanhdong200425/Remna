package com.dong.remna.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.dong.remna.R
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.common.RetryWait
import com.dong.remna.core.common.retryWait
import com.dong.remna.core.domain.auth.AuthErrorCodes

/**
 * The one place a [DomainError] becomes words on screen.
 *
 * It is a composable rather than something the ViewModel does, so no ViewModel has to hold a
 * `Context` to produce a sentence, and the same failure reads the same way on every screen.
 *
 * [DomainError.Api] is answered with the backend's own `message`. That is safe by design: the
 * envelope in `analysis-api.exception.ts` is written for users, and it carries the only text that
 * can explain a rejected draft or an expired analysis specifically.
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

    is DomainError.Api -> when (error.code) {
        AuthErrorCodes.RATE_LIMITED -> rateLimitedMessage(error.retryAfterSeconds)
        AuthErrorCodes.INVALID_CREDENTIALS -> stringResource(R.string.auth_error_invalid_credentials)
        AuthErrorCodes.INVALID_CODE -> stringResource(R.string.auth_error_invalid_code)
        AuthErrorCodes.GOOGLE_TOKEN_INVALID -> stringResource(R.string.auth_error_google)
        else -> error.message
    }

    is DomainError.Unknown -> stringResource(R.string.error_unknown)
}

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
