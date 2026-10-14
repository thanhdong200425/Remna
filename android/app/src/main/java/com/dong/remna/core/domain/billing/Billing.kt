package com.dong.remna.core.domain.billing

import com.dong.remna.core.common.AppResult

/** The two ways to pay for Remnas Pro. */
enum class PlanId {
    Monthly,
    Yearly,
}

/**
 * One plan as the store sells it.
 *
 * The prices are text that the store has already formatted, with the currency sign. The app never
 * builds a price itself, so a screen shows no price that the store does not charge.
 *
 * @param price the price of one period: one month for [PlanId.Monthly], one year for
 *   [PlanId.Yearly].
 * @param pricePerMonth the yearly price divided by 12. Null for the monthly plan.
 * @param trialDays the free days before the first payment. Null when the plan has no free trial.
 */
data class PlanOffer(val id: PlanId, val price: String, val pricePerMonth: String?, val trialDays: Int?)

/**
 * The purchase of Remnas Pro.
 *
 * Step 1 has no Google Play Billing. The debug build binds a fake that changes the plan on the
 * development server, and the release build binds one that answers "not available". Each source
 * set has its own Hilt module, so the fake cannot be in a release build.
 */
interface Billing {
    /** The plans to show on the paywall, in no fixed order. */
    suspend fun offers(): AppResult<List<PlanOffer>>

    /** Buys [plan]. After a success the usage of the account already shows the new plan. */
    suspend fun buy(plan: PlanId): AppResult<Unit>
}
