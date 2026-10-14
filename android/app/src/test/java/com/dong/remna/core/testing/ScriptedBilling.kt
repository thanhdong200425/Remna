package com.dong.remna.core.testing

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.domain.billing.Billing
import com.dong.remna.core.domain.billing.PlanId
import com.dong.remna.core.domain.billing.PlanOffer
import kotlinx.coroutines.CompletableDeferred

/**
 * Scripted [Billing] for the paywall ViewModel.
 *
 * Not named `FakeBilling`: that is the class of the debug build, which talks to the development
 * server.
 */
class ScriptedBilling : Billing {
    var offersResult: AppResult<List<PlanOffer>> = AppResult.Success(BillingFixtures.offers)
    var buyResult: AppResult<Unit> = AppResult.Success(Unit)

    /** True: the account is Pro after the restore. */
    var restoreResult: AppResult<Boolean> = AppResult.Success(false)
    var restoreCalls = 0

    /** Holds [buy] open, so a test can look at the screen while the purchase runs. */
    var buyGate: CompletableDeferred<Unit>? = null

    val bought = mutableListOf<PlanId>()

    override suspend fun offers(): AppResult<List<PlanOffer>> = offersResult

    override suspend fun buy(plan: PlanId): AppResult<Unit> {
        bought += plan
        buyGate?.await()
        return buyResult
    }

    override suspend fun restore(): AppResult<Boolean> {
        restoreCalls++
        return restoreResult
    }
}

object BillingFixtures {
    val monthly = PlanOffer(id = PlanId.Monthly, price = "$4.99", pricePerMonth = null, trialDays = null)
    val yearly = PlanOffer(id = PlanId.Yearly, price = "$29.99", pricePerMonth = "$2.50", trialDays = 7)

    /** Monthly first on purpose: the ViewModel must put the yearly plan first by itself. */
    val offers = listOf(monthly, yearly)
}
