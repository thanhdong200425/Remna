@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.data.usage

import com.dong.remna.core.domain.usage.Plan
import com.dong.remna.core.domain.usage.ScanUsage
import kotlinx.serialization.Serializable
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** The body of `GET /me/usage`. [resetsAt] is an ISO-8601 instant in UTC. */
@Serializable
data class ScanUsageDto(val plan: String, val used: Int, val limit: Int, val resetsAt: String)

/** Throws for a plan this app does not know. The caller maps inside `apiCall`, so it is a failure. */
internal fun ScanUsageDto.toDomain(): ScanUsage = ScanUsage(
    plan = when (plan) {
        "free" -> Plan.Free
        "pro" -> Plan.Pro
        else -> error("Unexpected plan: $plan")
    },
    used = used,
    limit = limit,
    resetsAt = Instant.parse(resetsAt),
)
