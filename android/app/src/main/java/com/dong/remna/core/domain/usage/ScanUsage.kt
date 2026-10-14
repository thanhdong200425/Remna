@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.domain.usage

import com.dong.remna.core.common.AppResult
import kotlinx.coroutines.flow.StateFlow
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** The plan of the account. Every account is [Free] until a purchase is checked on the server. */
enum class Plan {
    Free,
    Pro,
}

/**
 * The scans of this week, as `GET /me/usage` answers.
 *
 * A scan is a screenshot with a result, or a kind switch with a result. The server counts, and the
 * app only shows the numbers. [resetsAt] is the next Monday 00:00 UTC, when [used] starts at 0
 * again.
 */
data class ScanUsage(val plan: Plan, val used: Int, val limit: Int, val resetsAt: Instant) {
    /** Never below 0. The server can answer `used` above `limit` after the limit was lowered. */
    val left: Int get() = (limit - used).coerceAtLeast(0)
}

/**
 * The scan usage of the signed-in user, kept in memory.
 *
 * No screen is the owner of this value: the Profile tab, the paywall and the limit sheet all read
 * it, and the analysis flow refreshes it after each scan.
 */
interface UsageRepository {
    /** Null until the first load, and again after [clear]. */
    val usage: StateFlow<ScanUsage?>

    /** `GET /me/usage`. A failure keeps the last value in [usage]. */
    suspend fun refresh(): AppResult<ScanUsage>

    /**
     * Forgets the value when the session ends, so the next user of this phone does not see it.
     * An answer of a [refresh] that is still on the way is dropped.
     */
    fun clear()
}
