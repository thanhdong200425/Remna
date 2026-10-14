@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.data.usage

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.usage.Plan
import com.dong.remna.core.domain.usage.ScanUsage
import com.dong.remna.core.testing.FakeConnectivityChecker
import com.dong.remna.core.testing.FakeRemnaApi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

class DefaultUsageRepositoryTest {

    private val api = FakeRemnaApi()
    private val connectivity = FakeConnectivityChecker()

    private fun TestScope.repository() = DefaultUsageRepository(
        api = api,
        connectivity = connectivity,
        ioDispatcher = StandardTestDispatcher(testScheduler),
    )

    private val free = ScanUsage(
        plan = Plan.Free,
        used = 1,
        limit = 3,
        resetsAt = Instant.parse("2026-10-19T00:00:00Z"),
    )

    @Test
    fun `the usage is null until the first load`() = runTest {
        assertNull(repository().usage.value)
    }

    @Test
    fun `a refresh publishes the plan, the numbers and the reset time`() = runTest {
        val repository = repository()

        val result = repository.refresh()

        assertEquals(AppResult.Success(free), result)
        assertEquals(free, repository.usage.value)
    }

    /** The body as the server sends it, read with the `Json` of the app. */
    @Test
    fun `the body of the server maps to the domain value`() {
        val json = Json { ignoreUnknownKeys = true }
        val dto = json.decodeFromString<ScanUsageDto>(
            """{"plan":"pro","used":2,"limit":30,"resetsAt":"2026-10-19T00:00:00.000Z"}""",
        )

        val usage = dto.toDomain()

        assertEquals(free.copy(plan = Plan.Pro, used = 2, limit = 30), usage)
        assertEquals(28, usage.left)
    }

    /** The limit can go down on the server while the count stays. */
    @Test
    fun `the scans that are left are never below zero`() {
        assertEquals(0, free.copy(used = 5, limit = 3).left)
    }

    @Test
    fun `a refresh that fails keeps the last value`() = runTest {
        val repository = repository()
        repository.refresh()

        api.usageFailure = IOException("connection reset")
        val result = repository.refresh()

        assertEquals(AppResult.Failure(DomainError.Unreachable), result)
        assertEquals(free, repository.usage.value)
    }

    /** A plan this version of the app does not know is a failure, not a wrong plan on screen. */
    @Test
    fun `an unknown plan is a failure and keeps the last value`() = runTest {
        val repository = repository()
        repository.refresh()

        api.usageResponse = api.usageResponse.copy(plan = "team")
        val result = repository.refresh()

        assertTrue((result as AppResult.Failure).error is DomainError.Unknown)
        assertEquals(free, repository.usage.value)
    }

    @Test
    fun `clear forgets the value`() = runTest {
        val repository = repository()
        repository.refresh()

        repository.clear()

        assertNull(repository.usage.value)
    }

    /** The answer belongs to the user who left. The next user of this phone must not see it. */
    @Test
    fun `an answer that arrives after clear is not published`() = runTest {
        val repository = repository()
        api.usageGate = CompletableDeferred()
        val request = launch { repository.refresh() }
        advanceUntilIdle()
        assertEquals(1, api.usageCalls)

        repository.clear()
        api.usageGate?.complete(Unit)
        request.join()

        assertNull(repository.usage.value)
    }
}
