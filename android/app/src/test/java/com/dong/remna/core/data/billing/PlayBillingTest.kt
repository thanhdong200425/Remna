package com.dong.remna.core.data.billing

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.billing.BillingErrorCodes
import com.dong.remna.core.domain.billing.PlanId
import com.dong.remna.core.testing.AuthFixtures
import com.dong.remna.core.testing.FakeAuthRepository
import com.dong.remna.core.testing.FakeBillingGateway
import com.dong.remna.core.testing.FakeConnectivityChecker
import com.dong.remna.core.testing.FakeRemnaApi
import com.dong.remna.core.testing.FakeUsageRepository
import com.dong.remna.core.testing.StoreFixtures
import com.dong.remna.core.testing.UsageFixtures
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** The release billing, with a fake Google Play and a fake server. */
class PlayBillingTest {

    private val gateway = FakeBillingGateway()
    private val api = FakeRemnaApi()
    private val usage = FakeUsageRepository(UsageFixtures.free)
    private val auth = FakeAuthRepository().apply { setUser(AuthFixtures.user) }

    private fun TestScope.billing() = PlayBilling(
        gateway = gateway,
        api = api,
        usage = usage,
        auth = auth,
        connectivity = FakeConnectivityChecker(),
        ioDispatcher = StandardTestDispatcher(testScheduler),
    )

    private fun conflict(code: String) = FakeRemnaApi.httpError(409, """{"code":"$code","message":"Conflict."}""")

    // --- Offers ---------------------------------------------------------------------------------

    @Test
    fun `the offers have the prices of Google and the free days of the trial`() = runTest {
        val offers = (billing().offers() as AppResult.Success).data

        assertEquals(listOf(PlanId.Monthly, PlanId.Yearly), offers.map { it.id })
        assertEquals(listOf("$4.99", "$29.99"), offers.map { it.price })
        assertEquals(listOf(null, 7), offers.map { it.trialDays })
    }

    @Test
    fun `no plan to sell is a failure`() = runTest {
        gateway.productsResult = AppResult.Success(emptyList())

        assertEquals(AppResult.Failure(DomainError.BillingUnavailable), billing().offers())
    }

    @Test
    fun `a failure of Google Play reaches the paywall`() = runTest {
        gateway.productsResult = AppResult.Failure(DomainError.Network)

        assertEquals(AppResult.Failure(DomainError.Network), billing().offers())
    }

    // --- Buy ------------------------------------------------------------------------------------

    @Test
    fun `a purchase sends the token to the server, then loads the usage again`() = runTest {
        usage.refreshResult = AppResult.Success(UsageFixtures.pro)

        val result = billing().buy(PlanId.Yearly)

        assertEquals(AppResult.Success(Unit), result)
        assertEquals(listOf(StoreFixtures.yearlyTrial to AuthFixtures.user.id), gateway.launches)
        assertEquals(listOf("purchase-1"), api.registeredPurchases)
        assertEquals(1, usage.refreshCalls)
        assertEquals(UsageFixtures.pro, usage.usage.value)
    }

    @Test
    fun `the monthly plan opens the sheet with the monthly offer`() = runTest {
        billing().buy(PlanId.Monthly)

        assertEquals(listOf(StoreFixtures.monthly), gateway.launches.map { it.first })
    }

    /** The server stored the purchase. The screens show the plan at the next load. */
    @Test
    fun `a purchase that the server accepted is a success also when the usage does not load`() = runTest {
        usage.refreshResult = AppResult.Failure(DomainError.Network)

        assertEquals(AppResult.Success(Unit), billing().buy(PlanId.Yearly))
    }

    @Test
    fun `a closed sheet is cancelled and sends nothing`() = runTest {
        gateway.launchResult = AppResult.Success(LaunchOutcome.Cancelled)

        val result = billing().buy(PlanId.Yearly)

        assertEquals(AppResult.Failure(DomainError.PurchaseCancelled), result)
        assertTrue(api.registeredPurchases.isEmpty())
        assertEquals(0, usage.refreshCalls)
    }

    /** The server stores a pending token, so a later notification from Google can finish it. */
    @Test
    fun `a pending purchase is sent, and the server answer makes it pending`() = runTest {
        gateway.launchResult = AppResult.Success(LaunchOutcome.Bought(StorePurchase("purchase-1", isPending = true)))
        api.purchaseFailures["purchase-1"] = conflict(BillingErrorCodes.PURCHASE_PENDING)

        val result = billing().buy(PlanId.Yearly)

        assertEquals(AppResult.Failure(DomainError.PurchasePending), result)
        assertEquals(listOf("purchase-1"), api.registeredPurchases)
    }

    @Test
    fun `a pending purchase stays pending when the server cannot be reached`() = runTest {
        gateway.launchResult = AppResult.Success(LaunchOutcome.Bought(StorePurchase("purchase-1", isPending = true)))
        api.purchaseFailures["purchase-1"] = IOException("connection reset")

        assertEquals(AppResult.Failure(DomainError.PurchasePending), billing().buy(PlanId.Yearly))
    }

    @Test
    fun `a purchase of another account keeps the code of the server`() = runTest {
        api.purchaseFailures["purchase-1"] = conflict(BillingErrorCodes.PURCHASE_OF_ANOTHER_ACCOUNT)

        val error = (billing().buy(PlanId.Yearly) as AppResult.Failure).error

        assertEquals(BillingErrorCodes.PURCHASE_OF_ANOTHER_ACCOUNT, (error as DomainError.Api).code)
        assertEquals(409, error.status)
    }

    @Test
    fun `a purchase with no answer from the server fails`() = runTest {
        api.purchaseFailures["purchase-1"] = IOException("connection reset")

        assertEquals(AppResult.Failure(DomainError.Unreachable), billing().buy(PlanId.Yearly))
    }

    /** Bought on another phone, or the answer of the server was lost. Restore sends the token. */
    @Test
    fun `a subscription that the Google account already has is restored`() = runTest {
        gateway.launchResult = AppResult.Success(LaunchOutcome.AlreadyOwned)
        gateway.purchasesResult = AppResult.Success(listOf(StoreFixtures.purchase))
        usage.refreshResult = AppResult.Success(UsageFixtures.pro)

        assertEquals(AppResult.Success(Unit), billing().buy(PlanId.Yearly))
        assertEquals(listOf("purchase-1"), api.registeredPurchases)
    }

    @Test
    fun `with no signed-in user nothing is bought`() = runTest {
        auth.setUser(null)

        assertEquals(AppResult.Failure(DomainError.BillingUnavailable), billing().buy(PlanId.Yearly))
        assertTrue(gateway.launches.isEmpty())
    }

    @Test
    fun `a plan that Google does not sell cannot be bought`() = runTest {
        gateway.productsResult = AppResult.Success(listOf(StoreFixtures.monthly))

        assertEquals(AppResult.Failure(DomainError.BillingUnavailable), billing().buy(PlanId.Yearly))
        assertTrue(gateway.launches.isEmpty())
    }

    // --- Restore --------------------------------------------------------------------------------

    @Test
    fun `restore sends every token, then loads the usage again`() = runTest {
        gateway.purchasesResult = AppResult.Success(
            listOf(StorePurchase("old", isPending = false), StorePurchase("new", isPending = false)),
        )
        usage.refreshResult = AppResult.Success(UsageFixtures.pro)

        val result = billing().restore()

        assertEquals(AppResult.Success(true), result)
        assertEquals(listOf("old", "new"), api.registeredPurchases)
        assertEquals(1, usage.refreshCalls)
    }

    @Test
    fun `a token that the server refuses does not stop the others`() = runTest {
        gateway.purchasesResult = AppResult.Success(
            listOf(StorePurchase("unknown", isPending = false), StorePurchase("good", isPending = false)),
        )
        api.purchaseFailures["unknown"] = FakeRemnaApi.httpError(400, """{"code":"INVALID_PURCHASE","message":"No."}""")
        usage.refreshResult = AppResult.Success(UsageFixtures.pro)

        assertEquals(AppResult.Success(true), billing().restore())
        assertEquals(listOf("unknown", "good"), api.registeredPurchases)
    }

    @Test
    fun `a token with no answer stops the restore`() = runTest {
        gateway.purchasesResult = AppResult.Success(
            listOf(StorePurchase("first", isPending = false), StorePurchase("second", isPending = false)),
        )
        api.purchaseFailures["first"] = IOException("connection reset")

        assertEquals(AppResult.Failure(DomainError.Unreachable), billing().restore())
        assertEquals(listOf("first"), api.registeredPurchases)
        assertEquals(0, usage.refreshCalls)
    }

    @Test
    fun `restore with no purchase only loads the usage`() = runTest {
        assertEquals(AppResult.Success(false), billing().restore())
        assertTrue(api.registeredPurchases.isEmpty())
        assertEquals(1, usage.refreshCalls)
    }

    @Test
    fun `restore on the free plan says when the purchase belongs to another account`() = runTest {
        gateway.purchasesResult = AppResult.Success(listOf(StoreFixtures.purchase))
        api.purchaseFailures["purchase-1"] = conflict(BillingErrorCodes.PURCHASE_OF_ANOTHER_ACCOUNT)

        val error = (billing().restore() as AppResult.Failure).error

        assertEquals(BillingErrorCodes.PURCHASE_OF_ANOTHER_ACCOUNT, (error as DomainError.Api).code)
    }

    @Test
    fun `restore on the free plan says when the payment is pending`() = runTest {
        gateway.purchasesResult = AppResult.Success(listOf(StorePurchase("purchase-1", isPending = true)))
        api.purchaseFailures["purchase-1"] = conflict(BillingErrorCodes.PURCHASE_PENDING)

        assertEquals(AppResult.Failure(DomainError.PurchasePending), billing().restore())
    }

    /** Another purchase made the account Pro, so the refused one does not matter. */
    @Test
    fun `restore on Pro ignores a token of another account`() = runTest {
        gateway.purchasesResult = AppResult.Success(listOf(StoreFixtures.purchase))
        api.purchaseFailures["purchase-1"] = conflict(BillingErrorCodes.PURCHASE_OF_ANOTHER_ACCOUNT)
        usage.refreshResult = AppResult.Success(UsageFixtures.pro)

        assertEquals(AppResult.Success(true), billing().restore())
    }

    @Test
    fun `restore fails when Google Play cannot list the purchases`() = runTest {
        gateway.purchasesResult = AppResult.Failure(DomainError.BillingUnavailable)

        assertEquals(AppResult.Failure(DomainError.BillingUnavailable), billing().restore())
        assertEquals(0, usage.refreshCalls)
    }

    /** The key name is the contract with `POST /billing/google/purchases`. */
    @Test
    fun `the body is the purchase token`() {
        assertEquals(
            """{"purchaseToken":"abc"}""",
            Json.encodeToString(GooglePurchaseDto.serializer(), GooglePurchaseDto("abc")),
        )
    }
}
