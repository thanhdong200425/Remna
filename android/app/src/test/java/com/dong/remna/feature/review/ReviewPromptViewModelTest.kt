package com.dong.remna.feature.review

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.analytics.AnalyticsEvent
import com.dong.remna.core.domain.analytics.AnalyticsTracker
import com.dong.remna.core.domain.review.ReviewPromptStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ReviewPromptViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val store = InMemoryReviewPromptStore()
    private val tracked = mutableListOf<AnalyticsEvent>()
    private var requests = 0
    private var result: AppResult<Unit> = AppResult.Success(Unit)
    private var gate: CompletableDeferred<Unit>? = null

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = ReviewPromptViewModel(
        review = {
            requests++
            gate?.await()
            result
        },
        store = store,
        analytics = AnalyticsTracker { tracked.add(it) },
    )

    @Test
    fun `the first own save asks after a short wait, sets the flag and tracks it`() = runTest {
        val viewModel = viewModel()

        viewModel.onOwnItemSaved()
        advanceTimeBy(ReviewPromptViewModel.POPUP_DELAY_MS - 1)
        runCurrent()
        assertEquals(0, requests)

        advanceUntilIdle()
        assertEquals(1, requests)
        assertTrue(store.requested.value)
        assertEquals(listOf("in_app_review_requested"), tracked.map { it.name })
    }

    @Test
    fun `a later save does not ask again`() = runTest {
        val viewModel = viewModel()

        viewModel.onOwnItemSaved()
        advanceUntilIdle()
        viewModel.onOwnItemSaved()
        advanceUntilIdle()

        assertEquals(1, requests)
    }

    @Test
    fun `an install that already asked never asks`() = runTest {
        store.requested.value = true

        viewModel().onOwnItemSaved()
        advanceUntilIdle()

        assertEquals(0, requests)
        assertTrue(tracked.isEmpty())
    }

    @Test
    fun `a failed request does not set the flag, so the next save asks again`() = runTest {
        result = AppResult.Failure(DomainError.Network)
        val viewModel = viewModel()

        viewModel.onOwnItemSaved()
        advanceUntilIdle()
        assertFalse(store.requested.value)
        assertTrue(tracked.isEmpty())

        result = AppResult.Success(Unit)
        viewModel.onOwnItemSaved()
        advanceUntilIdle()
        assertEquals(2, requests)
        assertTrue(store.requested.value)
    }

    /** Two saves close together: the flag is not set yet, so the guard must stop the second ask. */
    @Test
    fun `two saves while a request runs ask once`() = runTest {
        gate = CompletableDeferred()
        val viewModel = viewModel()

        viewModel.onOwnItemSaved()
        advanceUntilIdle()
        viewModel.onOwnItemSaved()
        gate!!.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, requests)
    }

    private class InMemoryReviewPromptStore : ReviewPromptStore {
        override val requested = MutableStateFlow(false)

        override suspend fun markRequested(): AppResult<Unit> {
            requested.value = true
            return AppResult.Success(Unit)
        }
    }
}
