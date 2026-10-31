package com.dong.remna.core.data.feedback

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.feedback.FeedbackCategory
import com.dong.remna.core.domain.feedback.isFeedbackRateLimited
import com.dong.remna.core.domain.feedback.isInvalidFeedback
import com.dong.remna.core.testing.FakeConnectivityChecker
import com.dong.remna.core.testing.FakeRemnaApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultFeedbackRepositoryTest {

    private val api = FakeRemnaApi()

    private fun TestScope.repository() = DefaultFeedbackRepository(
        api = api,
        buildInfo = AppBuildInfo(appVersion = "1.0 (1)", osVersion = "Android 16"),
        connectivity = FakeConnectivityChecker(),
        ioDispatcher = StandardTestDispatcher(testScheduler),
    )

    @Test
    fun `the message goes with the app version and the Android version`() = runTest {
        val result = repository().send("The word card shows the wrong example.", FeedbackCategory.Bug)

        assertEquals(AppResult.Success(Unit), result)
        assertEquals(
            listOf(FeedbackDto("The word card shows the wrong example.", "1.0 (1)", "Android 16", "bug")),
            api.sentFeedback,
        )
    }

    /** The key names are the contract with `POST /feedback`. */
    @Test
    fun `the body has the four keys of the contract`() {
        val body = Json.encodeToString(
            FeedbackDto.serializer(),
            FeedbackDto("Hello", "1.0 (1)", "Android 16", "enhancement"),
        )

        assertEquals(
            """{"message":"Hello","appVersion":"1.0 (1)","osVersion":"Android 16","category":"enhancement"}""",
            body,
        )
    }

    @Test
    fun `each feedback type uses its API value`() = runTest {
        FeedbackCategory.entries.forEach { category ->
            repository().send("Hello", category)
        }

        assertEquals(listOf("bug", "enhancement", "other"), api.sentFeedback.map { it.category })
    }

    @Test
    fun `too many messages is its own failure`() = runTest {
        api.feedbackFailure = FakeRemnaApi.httpError(
            429,
            """{"code":"RATE_LIMITED","message":"Too many requests."}""",
        )

        val result = repository().send("Hello", FeedbackCategory.Other)

        assertTrue((result as AppResult.Failure).error.isFeedbackRateLimited)
    }

    @Test
    fun `a refused message keeps the field error of the server`() = runTest {
        api.feedbackFailure = FakeRemnaApi.httpError(
            400,
            """{"code":"INVALID_FEEDBACK","message":"Check your message.",""" +
                """"fieldErrors":{"message":"Write 1 to 2,000 characters."}}""",
        )

        val error = (repository().send("Hello", FeedbackCategory.Other) as AppResult.Failure).error

        assertTrue(error.isInvalidFeedback)
        assertEquals("Write 1 to 2,000 characters.", (error as DomainError.Api).fieldErrors["message"])
    }
}
