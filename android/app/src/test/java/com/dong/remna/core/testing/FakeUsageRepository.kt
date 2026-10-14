@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.testing

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.domain.usage.Plan
import com.dong.remna.core.domain.usage.ScanUsage
import com.dong.remna.core.domain.usage.UsageRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** Scripted [UsageRepository]. The real one is tested against [FakeRemnaApi]. */
class FakeUsageRepository(initial: ScanUsage? = null) : UsageRepository {
    private val cache = MutableStateFlow(initial)
    override val usage: StateFlow<ScanUsage?> = cache.asStateFlow()

    /** What [refresh] answers. A success is also published, like the real repository does. */
    var refreshResult: AppResult<ScanUsage> = AppResult.Success(UsageFixtures.free)
    var refreshCalls = 0
    var clearCalls = 0

    override suspend fun refresh(): AppResult<ScanUsage> {
        refreshCalls++
        return refreshResult.also { if (it is AppResult.Success) cache.value = it.data }
    }

    override fun clear() {
        clearCalls++
        cache.value = null
    }
}

object UsageFixtures {
    /** The next Monday 00:00 UTC after the tests' "now". */
    val resetsAt: Instant = Instant.parse("2026-10-19T00:00:00Z")

    val free = ScanUsage(plan = Plan.Free, used = 1, limit = 3, resetsAt = resetsAt)
    val pro = ScanUsage(plan = Plan.Pro, used = 1, limit = 30, resetsAt = resetsAt)
}
