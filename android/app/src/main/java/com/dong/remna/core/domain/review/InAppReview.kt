package com.dong.remna.core.domain.review

import com.dong.remna.core.common.AppResult
import kotlinx.coroutines.flow.Flow

/**
 * The Google Play rating popup (In-App Review, vc11, 2026-12-03).
 *
 * Success means Google finished its flow. It does not mean the popup showed: Google decides that
 * and does not tell the app. A Failure means the flow could not start (no Activity on screen, no
 * Play Store, a Play error).
 */
fun interface InAppReview {
    suspend fun request(): AppResult<Unit>
}

/** Remembers that the app already asked Google for the popup, so it asks once per install. */
interface ReviewPromptStore {
    val requested: Flow<Boolean>

    suspend fun markRequested(): AppResult<Unit>
}
