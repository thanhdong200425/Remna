package com.dong.remna.core.testing

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.data.billing.BillingGateway
import com.dong.remna.core.data.billing.LaunchOutcome
import com.dong.remna.core.data.billing.PricePhase
import com.dong.remna.core.data.billing.StoreOffer
import com.dong.remna.core.data.billing.StorePurchase

/** Scripted [BillingGateway], so `PlayBilling` runs with no Google Play. */
class FakeBillingGateway : BillingGateway {
    var productsResult: AppResult<List<StoreOffer>> = AppResult.Success(StoreFixtures.allOffers)
    var launchResult: AppResult<LaunchOutcome> = AppResult.Success(LaunchOutcome.Bought(StoreFixtures.purchase))
    var purchasesResult: AppResult<List<StorePurchase>> = AppResult.Success(emptyList())

    /** The offer and the account id of each sheet. */
    val launches = mutableListOf<Pair<StoreOffer, String>>()

    override suspend fun products(): AppResult<List<StoreOffer>> = productsResult

    override suspend fun launch(offer: StoreOffer, accountId: String): AppResult<LaunchOutcome> {
        launches += offer to accountId
        return launchResult
    }

    override suspend fun purchases(): AppResult<List<StorePurchase>> = purchasesResult
}

/** The offers of the product in Play Console: two base plans, and a trial on the yearly one. */
object StoreFixtures {
    private fun phase(micros: Long, text: String, period: String, cycles: Int = 0) = PricePhase(
        priceMicros = micros,
        currencyCode = "USD",
        formattedPrice = text,
        billingPeriod = period,
        cycles = cycles,
    )

    val monthly = StoreOffer(
        basePlanId = "monthly",
        offerId = null,
        offerToken = "token-monthly",
        phases = listOf(phase(4_990_000, "$4.99", "P1M")),
    )
    val yearly = StoreOffer(
        basePlanId = "yearly",
        offerId = null,
        offerToken = "token-yearly",
        phases = listOf(phase(29_990_000, "$29.99", "P1Y")),
    )
    val yearlyTrial = StoreOffer(
        basePlanId = "yearly",
        offerId = "trial-7d",
        offerToken = "token-yearly-trial",
        phases = listOf(phase(0, "Free", "P7D", cycles = 1), phase(29_990_000, "$29.99", "P1Y")),
    )

    /** The base plan offer first on purpose: the trial must still win. */
    val allOffers = listOf(monthly, yearly, yearlyTrial)

    val purchase = StorePurchase(purchaseToken = "purchase-1", isPending = false)
}
