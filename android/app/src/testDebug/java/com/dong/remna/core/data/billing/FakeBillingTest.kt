package com.dong.remna.core.data.billing

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.billing.PlanId
import com.dong.remna.core.domain.billing.PlanOffer
import com.dong.remna.core.testing.FakeConnectivityChecker
import com.dong.remna.core.testing.FakeUsageRepository
import com.dong.remna.core.testing.UsageFixtures
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * The billing of the debug build. This test is in `src/testDebug`, because the class it tests is
 * only in `src/debug`.
 */
class FakeBillingTest {

    private val api = RecordingDevApi()
    private val usage = FakeUsageRepository(UsageFixtures.free)

    private fun TestScope.billing() = FakeBilling(
        api = api,
        usage = usage,
        connectivity = FakeConnectivityChecker(),
        ioDispatcher = StandardTestDispatcher(testScheduler),
    )

    /** The prices decided on 2026-10-14. The paywall shows them as they are. */
    @Test
    fun `the offers are the two fixed plans`() = runTest {
        val offers = (billing().offers() as AppResult.Success).data

        assertEquals(
            setOf(
                PlanOffer(id = PlanId.Monthly, price = "$4.99", pricePerMonth = null, trialDays = null),
                PlanOffer(id = PlanId.Yearly, price = "$29.99", pricePerMonth = "$2.50", trialDays = 7),
            ),
            offers.toSet(),
        )
    }

    @Test
    fun `a purchase makes the user Pro on the server, then loads the usage again`() = runTest {
        usage.refreshResult = AppResult.Success(UsageFixtures.pro)

        val result = billing().buy(PlanId.Yearly)

        assertEquals(AppResult.Success(Unit), result)
        assertEquals(listOf(DevPlanDto("pro")), api.plans)
        assertEquals(1, usage.refreshCalls)
        assertEquals(UsageFixtures.pro, usage.usage.value)
    }

    @Test
    fun `a purchase with no answer fails and does not load the usage`() = runTest {
        api.failure = IOException("connection reset")

        val result = billing().buy(PlanId.Monthly)

        assertEquals(AppResult.Failure(DomainError.Unreachable), result)
        assertEquals(0, usage.refreshCalls)
    }

    /** The plan changed on the server, but the screens still show the old one. So it is a failure. */
    @Test
    fun `a purchase fails when the usage cannot be loaded after it`() = runTest {
        usage.refreshResult = AppResult.Failure(DomainError.Network)

        val result = billing().buy(PlanId.Yearly)

        assertTrue(result is AppResult.Failure)
        assertEquals(listOf(DevPlanDto("pro")), api.plans)
    }

    /** No store in the debug build: restore only loads the plan again, with no call to change it. */
    @Test
    fun `restore loads the usage again and says whether the account is Pro`() = runTest {
        usage.refreshResult = AppResult.Success(UsageFixtures.pro)

        assertEquals(AppResult.Success(true), billing().restore())
        assertEquals(1, usage.refreshCalls)
        assertTrue(api.plans.isEmpty())
    }

    @Test
    fun `restore on the free plan is false`() = runTest {
        assertEquals(AppResult.Success(false), billing().restore())
    }

    @Test
    fun `restore fails when the usage cannot be loaded`() = runTest {
        usage.refreshResult = AppResult.Failure(DomainError.Network)

        assertEquals(AppResult.Failure(DomainError.Network), billing().restore())
    }

    /** The key name and the value are the contract with `PUT /dev/plan`. */
    @Test
    fun `the body is the plan name of the server`() {
        assertEquals("""{"plan":"pro"}""", Json.encodeToString(DevPlanDto.serializer(), DevPlanDto("pro")))
    }
}

private class RecordingDevApi : DevApi {
    var failure: Throwable? = null
    val plans = mutableListOf<DevPlanDto>()

    override suspend fun setPlan(body: DevPlanDto) {
        plans += body
        failure?.let { throw it }
    }
}
