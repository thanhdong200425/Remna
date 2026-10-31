package com.dong.remna.core.testing

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.domain.feedback.FeedbackCategory
import com.dong.remna.core.domain.feedback.FeedbackRepository
import kotlinx.coroutines.CompletableDeferred

/** Scripted [FeedbackRepository]. The real one is tested against [FakeRemnaApi]. */
class FakeFeedbackRepository : FeedbackRepository {
    var sendResult: AppResult<Unit> = AppResult.Success(Unit)

    /** Holds [send] open, so a test can look at the screen while the request runs. */
    var sendGate: CompletableDeferred<Unit>? = null

    val sent = mutableListOf<String>()
    val sentCategories = mutableListOf<FeedbackCategory>()

    override suspend fun send(message: String, category: FeedbackCategory): AppResult<Unit> {
        sent += message
        sentCategories += category
        sendGate?.await()
        return sendResult
    }
}
