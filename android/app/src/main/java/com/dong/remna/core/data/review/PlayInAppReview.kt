package com.dong.remna.core.data.review

import android.content.Context
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.data.billing.CurrentActivity
import com.dong.remna.core.domain.review.InAppReview
import com.google.android.play.core.ktx.launchReview
import com.google.android.play.core.ktx.requestReview
import com.google.android.play.core.review.ReviewManager
import com.google.android.play.core.review.ReviewManagerFactory
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [InAppReview] with the Play In-App Review library.
 *
 * The popup needs the Activity on screen. [CurrentActivity] gives it, like for the purchase sheet.
 * Google shows the real popup only to an app installed from Play. A debug build finishes the flow
 * with no popup.
 */
@Singleton
class PlayInAppReview
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val currentActivity: CurrentActivity,
) : InAppReview {

    private val manager: ReviewManager by lazy { ReviewManagerFactory.create(context) }

    override suspend fun request(): AppResult<Unit> {
        return try {
            val info = manager.requestReview()
            // Read after the request: it calls Play and can take time, and the user may leave the app.
            val activity = currentActivity.get()
                ?: return AppResult.Failure(DomainError.Unknown(IllegalStateException("No Activity on screen")))
            manager.launchReview(activity, info)
            AppResult.Success(Unit)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            // ReviewException (no Play Store, Play error) and every other error: try again on the next save.
            AppResult.Failure(DomainError.Unknown(error))
        }
    }
}
