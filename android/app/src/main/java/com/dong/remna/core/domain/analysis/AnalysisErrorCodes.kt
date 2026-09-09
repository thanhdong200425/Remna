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
