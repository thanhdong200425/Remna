package com.dong.remna.feature.profile.ui

import app.cash.turbine.test
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.feedback.FeedbackCategory
import com.dong.remna.core.testing.FakeFeedbackRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FeedbackViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val feedback = FakeFeedbackRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `Send is off for an empty message and for one that is too long`() = runTest {
        val viewModel = FeedbackViewModel(feedback)
        assertFalse(viewModel.uiState.value.canSend)

        viewModel.onMessageChange("   ")
        assertFalse(viewModel.uiState.value.canSend)

        viewModel.onMessageChange("a".repeat(2_000))
        assertTrue(viewModel.uiState.value.canSend)
        assertFalse(viewModel.uiState.value.tooLong)

        viewModel.onMessageChange("a".repeat(2_001))
        assertFalse(viewModel.uiState.value.canSend)
        assertTrue(viewModel.uiState.value.tooLong)

        viewModel.send()
        advanceUntilIdle()
        assertTrue(feedback.sent.isEmpty())
    }

    @Test
    fun `a message is sent without the spaces at its ends, and the host is told`() = runTest {
        val viewModel = FeedbackViewModel(feedback)
        viewModel.onCategoryChange(FeedbackCategory.Bug)
        viewModel.onMessageChange("  The word card shows the wrong example.\n")

        viewModel.events.test {
            viewModel.send()
            advanceUntilIdle()

            assertEquals(FeedbackEvent.Sent, awaitItem())
        }
        assertEquals(listOf("The word card shows the wrong example."), feedback.sent)
        assertEquals(listOf(FeedbackCategory.Bug), feedback.sentCategories)
    }

    @Test
    fun `a second tap while the message is on the way sends one request`() = runTest {
        feedback.sendGate = CompletableDeferred()
        val viewModel = FeedbackViewModel(feedback)
        viewModel.onMessageChange("Hello")

        viewModel.send()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.sending)
        viewModel.send()
        advanceUntilIdle()

        assertEquals(1, feedback.sent.size)
    }

    @Test
    fun `a send with no answer says so, keeps the text and can be tried again`() = runTest {
        feedback.sendResult = AppResult.Failure(DomainError.Network)
        val viewModel = FeedbackViewModel(feedback)
        viewModel.onCategoryChange(FeedbackCategory.Enhancement)
        viewModel.onMessageChange("Hello")

        viewModel.send()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(FeedbackError.Failed, state.error)
        assertEquals("Hello", state.message)
        assertEquals(FeedbackCategory.Enhancement, state.category)
        assertTrue(state.canSend)

        viewModel.send()
        advanceUntilIdle()
        assertEquals(listOf(FeedbackCategory.Enhancement, FeedbackCategory.Enhancement), feedback.sentCategories)
    }

    @Test
    fun `feedback defaults to Other and selecting a type keeps the message`() = runTest {
        val viewModel = FeedbackViewModel(feedback)
        assertEquals(FeedbackCategory.Other, viewModel.uiState.value.category)
        viewModel.onMessageChange("Hello")
        viewModel.onCategoryChange(FeedbackCategory.Enhancement)

        assertEquals("Hello", viewModel.uiState.value.message)
        assertEquals(FeedbackCategory.Enhancement, viewModel.uiState.value.category)
    }

    @Test
    fun `the message and type cannot change during a send`() = runTest {
        feedback.sendGate = CompletableDeferred()
        val viewModel = FeedbackViewModel(feedback)
        viewModel.onMessageChange("Hello")
        viewModel.onCategoryChange(FeedbackCategory.Bug)
        viewModel.send()
        advanceUntilIdle()

        viewModel.onCategoryChange(FeedbackCategory.Other)
        viewModel.onMessageChange("Changed")

        assertEquals("Hello", viewModel.uiState.value.message)
        assertEquals(FeedbackCategory.Bug, viewModel.uiState.value.category)
    }

    @Test
    fun `too many messages in a day has its own sentence`() = runTest {
        feedback.sendResult = AppResult.Failure(DomainError.Api(429, "RATE_LIMITED", "Too many requests."))
        val viewModel = FeedbackViewModel(feedback)
        viewModel.onMessageChange("Hello")

        viewModel.send()
        advanceUntilIdle()

        assertEquals(FeedbackError.RateLimited, viewModel.uiState.value.error)
    }

    @Test
    fun `a message the server refuses shows the sentence of the server`() = runTest {
        feedback.sendResult = AppResult.Failure(
            DomainError.Api(
                status = 400,
                code = "INVALID_FEEDBACK",
                message = "Check your message.",
                fieldErrors = mapOf("message" to "Write 1 to 2,000 characters."),
            ),
        )
        val viewModel = FeedbackViewModel(feedback)
        viewModel.onMessageChange("Hello")

        viewModel.send()
        advanceUntilIdle()

        assertEquals(FeedbackError.Refused("Write 1 to 2,000 characters."), viewModel.uiState.value.error)
    }

    @Test
    fun `typing removes the error of the last send`() = runTest {
        feedback.sendResult = AppResult.Failure(DomainError.Network)
        val viewModel = FeedbackViewModel(feedback)
        viewModel.onMessageChange("Hello")
        viewModel.send()
        advanceUntilIdle()

        viewModel.onMessageChange("Hello again")

        assertNull(viewModel.uiState.value.error)
    }
}
