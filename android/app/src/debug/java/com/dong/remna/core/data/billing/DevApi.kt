package com.dong.remna.core.data.billing

import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.PUT

/** The body of `PUT /dev/plan`: "free" or "pro". */
@Serializable
data class DevPlanDto(val plan: String)

/**
 * The development route that changes the plan of the signed-in user. Debug only.
 *
 * It is in `src/debug` and not in `RemnaApi`, so a release build has no code that can call it.
 * The server has the route only when `DEV_PLAN_SWITCH=true`, and answers 404 without it.
 */
interface DevApi {
    /** Answers 204 with no body. */
    @PUT("dev/plan")
    suspend fun setPlan(@Body body: DevPlanDto)
}
