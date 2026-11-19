package com.dong.remna.core.domain.feedback

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError

/** The longest message `POST /feedback` takes. The server has the same limit. */
const val MAX_FEEDBACK_CHARS = 2_000

/** JSON name of the message in the `fieldErrors` of `INVALID_FEEDBACK`. */
const val FEEDBACK_MESSAGE_FIELD = "message"

/** JSON name of the category in the `fieldErrors` of `INVALID_FEEDBACK`. */
const val FEEDBACK_CATEGORY_FIELD = "category"

/** The three types offered by Help & feedback. */
enum class FeedbackCategory {
    Bug,
    Enhancement,
    Other,
}

/** The message a user writes on the Help & feedback screen. */
interface FeedbackRepository {
    /**
     * `POST /feedback`. The app version and the Android version go with the message, so a report
     * of a problem says where it happened.
     */
    suspend fun send(message: String, category: FeedbackCategory): AppResult<Unit>
}

/** The server takes at most 5 messages per 24 hours from one user. */
val DomainError.isFeedbackRateLimited: Boolean
    get() = this is DomainError.Api && code == RATE_LIMITED

/** The server refused the message: it is empty, or longer than [MAX_FEEDBACK_CHARS]. */
val DomainError.isInvalidFeedback: Boolean
    get() = this is DomainError.Api && code == INVALID_FEEDBACK

private const val RATE_LIMITED = "RATE_LIMITED"
private const val INVALID_FEEDBACK = "INVALID_FEEDBACK"
