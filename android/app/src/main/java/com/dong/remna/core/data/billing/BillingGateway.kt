package com.dong.remna.core.data.billing

import com.dong.remna.core.common.AppResult

/**
 * Google Play Billing, as [PlayBilling] needs it.
 *
 * The interface has no type of the Google library, so a unit test can give [PlayBilling] a fake.
 * [GooglePlayBillingGateway] is the only class that talks to the library.
 */
interface BillingGateway {
    /**
     * Every offer of the product [PlayProduct.ID] that Google sells to this Google account.
     *
     * Google leaves out an offer the account cannot get, for example a free trial that it already
     * used.
     */
    suspend fun products(): AppResult<List<StoreOffer>>

    /**
     * Shows the Google purchase sheet over the screen on top, and waits until it closes.
     *
     * @param accountId the Remnas user id. Google stores it with the purchase, and the server
     *   compares it with the user who sends the token.
     */
    suspend fun launch(offer: StoreOffer, accountId: String): AppResult<LaunchOutcome>

    /** The purchases of [PlayProduct.ID] that this Google account has now, pending ones too. */
    suspend fun purchases(): AppResult<List<StorePurchase>>
}

/** The subscription in Play Console. */
object PlayProduct {
    const val ID = "remnas_pro"
    const val MONTHLY_BASE_PLAN = "monthly"
    const val YEARLY_BASE_PLAN = "yearly"
}

/**
 * One offer of a base plan.
 *
 * @param offerId null for the offer of the base plan itself, for example "trial-7d" for a trial.
 * @param offerToken what the Google sheet needs to sell this offer.
 * @param phases the prices in time order. The last one is the price that repeats.
 */
data class StoreOffer(
    val basePlanId: String,
    val offerId: String?,
    val offerToken: String,
    val phases: List<PricePhase>,
)

/**
 * One price of an offer.
 *
 * @param priceMicros the price times 1,000,000. 0 for a free phase.
 * @param formattedPrice the price as Google shows it, with the currency sign.
 * @param billingPeriod an ISO 8601 period, for example `P1M`, `P1Y` or `P7D`.
 * @param cycles how many periods the phase lasts. 0 for the price that repeats.
 */
data class PricePhase(
    val priceMicros: Long,
    val currencyCode: String,
    val formattedPrice: String,
    val billingPeriod: String,
    val cycles: Int,
)

/** @param isPending true while Google Play has not finished the payment. */
data class StorePurchase(val purchaseToken: String, val isPending: Boolean)

/** How the Google purchase sheet closed. */
sealed interface LaunchOutcome {
    data class Bought(val purchase: StorePurchase) : LaunchOutcome

    /** The user closed the sheet. */
    data object Cancelled : LaunchOutcome

    /** This Google account has the subscription already. */
    data object AlreadyOwned : LaunchOutcome
}
