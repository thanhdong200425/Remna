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
 * The release build binds Google Play Billing. The debug build binds a fake that changes the plan
 * on the development server: Google Play has no product for the debug app id. Each source set has
 * its own Hilt module, so the fake cannot be in a release build.
 *
 * The server checks every purchase. The app never decides by itself that a user is Pro.
 */
interface Billing {
    /** The plans to show on the paywall, in no fixed order. */
    suspend fun offers(): AppResult<List<PlanOffer>>

    /**
     * Buys [plan]. After a success the usage of the account already shows the new plan.
     *
     * A closed Google sheet fails with `DomainError.PurchaseCancelled`. A payment that is not done
     * yet fails with `DomainError.PurchasePending`.
     */
    suspend fun buy(plan: PlanId): AppResult<Unit>

    /**
     * Sends the purchases of this Google account to the server, then loads the usage again.
     *
     * @return true when the account is Pro after it.
     */
    suspend fun restore(): AppResult<Boolean>
}

/** The `code` values of `POST /billing/google/purchases` that the app reads. */
object BillingErrorCodes {
    /** 409. The purchase is linked to another Remnas account. */
    const val PURCHASE_OF_ANOTHER_ACCOUNT = "PURCHASE_OF_ANOTHER_ACCOUNT"

    /** 409. Google Play has not finished the payment yet. */
    const val PURCHASE_PENDING = "PURCHASE_PENDING"
}
