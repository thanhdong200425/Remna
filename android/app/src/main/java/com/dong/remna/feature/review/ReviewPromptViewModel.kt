package com.dong.remna.feature.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.domain.analytics.AnalyticsEvent
import com.dong.remna.core.domain.analytics.AnalyticsTracker
import com.dong.remna.core.domain.analytics.track
import com.dong.remna.core.domain.review.InAppReview
import com.dong.remna.core.domain.review.ReviewPromptStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Asks Google for the rating popup after the user saves their own item (vc11, 2026-12-03).
 *
 * Hosted at the root of the signed-in back stack, so the request keeps running when the save
 * screen closes. The user chose: after the first saved item that is not a sample, once per install.
 *
 * - The flag is set only when the request succeeds. A failure (no Activity, Play error) asks again
 *   on the next save.
 * - Users who saved items before vc11 are asked on their next save: the flag is new for them too.
 */
@HiltViewModel
class ReviewPromptViewModel
@Inject
constructor(
    private val review: InAppReview,
    private val store: ReviewPromptStore,
    private val analytics: AnalyticsTracker,
) : ViewModel() {

    private var running: Job? = null

    fun onOwnItemSaved() {
        // Two saves close together must not ask twice. The flag is not set until the first ask ends.
        if (running?.isActive == true) return
        running = viewModelScope.launch {
            if (store.requested.first()) return@launch
            // The saved item and its message show first, so the popup does not cover them.
            delay(POPUP_DELAY_MS)
            if (review.request() is AppResult.Success) {
                store.markRequested()
                analytics.track(AnalyticsEvent.inAppReviewRequested())
            }
        }
    }

    internal companion object {
        const val POPUP_DELAY_MS = 1_500L
    }
}
