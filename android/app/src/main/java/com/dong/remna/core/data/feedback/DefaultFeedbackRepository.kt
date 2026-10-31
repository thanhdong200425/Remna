package com.dong.remna.core.data.feedback

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.Dispatcher
import com.dong.remna.core.common.RemnaDispatcher
import com.dong.remna.core.data.network.ConnectivityChecker
import com.dong.remna.core.data.network.RemnaApi
import com.dong.remna.core.data.network.apiCall
import com.dong.remna.core.domain.feedback.FeedbackCategory
import com.dong.remna.core.domain.feedback.FeedbackRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Sends a feedback message. Nothing is kept on the phone. */
@Singleton
class DefaultFeedbackRepository
@Inject
constructor(
    private val api: RemnaApi,
    private val buildInfo: AppBuildInfo,
    private val connectivity: ConnectivityChecker,
    @param:Dispatcher(RemnaDispatcher.IO) private val ioDispatcher: CoroutineDispatcher,
) : FeedbackRepository {

    override suspend fun send(message: String, category: FeedbackCategory): AppResult<Unit> =
        withContext(ioDispatcher) {
            apiCall(connectivity) {
                api.sendFeedback(
                    FeedbackDto(
                        message = message,
                        appVersion = buildInfo.appVersion,
                        osVersion = buildInfo.osVersion,
                        category = when (category) {
                            FeedbackCategory.Bug -> "bug"
                            FeedbackCategory.Enhancement -> "enhancement"
                            FeedbackCategory.Other -> "other"
                        },
                    ),
                )
            }
        }
}
