package com.dong.remna.core.domain.analysis

import com.dong.remna.core.common.DomainError

/**
 * The backend's two "there is nothing here for Remna" codes, from
 * `nestjs-backend/src/analysis/analysis.service.ts`: `UNSUPPORTED_SCREENSHOT` when the image was
 * read but held no event and no word, `UNREADABLE_SCREENSHOT` when it could not be read at all.
 */
private val NOTHING_TO_EXTRACT_CODES = setOf("UNSUPPORTED_SCREENSHOT", "UNREADABLE_SCREENSHOT")

/**
 * True when the analysis finished and found nothing usable.
 *
 * This is a normal outcome the UI explains, not a crash and not something to retry: the backend
 * deletes the uploaded image before reporting it, so sending the same bytes again can only produce
 * the same answer. The Preview screen shows an end state with "Try another" instead of Retry.
 */
val DomainError.isNothingToExtract: Boolean
    get() = this is DomainError.Api && code in NOTHING_TO_EXTRACT_CODES

/**
 * The backend saying the draft this flow is about no longer exists.
 *
 * Two causes, one answer: the analysis expired (the server purges unconfirmed drafts after 24 hours)
 * or it was cancelled from somewhere else. Either way retrying cannot help, so the confirm stops
 * asking and cleans up instead.
 */
val DomainError.isAnalysisGone: Boolean
    get() = this is DomainError.Api && code == ANALYSIS_NOT_FOUND

/**
 * The backend saying the screenshot holds nothing of the kind the user switched to.
 *
 * A normal answer, not a failure to retry: the server did not switch, the draft the user had is
 * still valid, and the server remembers the answer, so asking again can only say the same.
 */
val DomainError.isKindNotFound: Boolean
    get() = this is DomainError.Api && code == KIND_NOT_FOUND

/**
 * The backend saying the user has no scan left this week.
 *
 * Not a failure to retry: the same request gets the same answer until the week ends or the plan
 * changes. The server saved nothing, and a draft that was asked to switch is still on its kind.
 * The app shows the limit sheet and no Retry button.
 */
val DomainError.isScanLimitReached: Boolean
    get() = this is DomainError.Api && code == SCAN_LIMIT_REACHED

private const val ANALYSIS_NOT_FOUND = "ANALYSIS_NOT_FOUND"
private const val KIND_NOT_FOUND = "KIND_NOT_FOUND"
private const val SCAN_LIMIT_REACHED = "SCAN_LIMIT_REACHED"
