package com.dong.remna.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.dong.remna.R
import com.dong.remna.core.common.DomainError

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
    is DomainError.Api -> error.message
    is DomainError.Unknown -> stringResource(R.string.error_unknown)
}
