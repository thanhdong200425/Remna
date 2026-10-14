package com.dong.remna.core.data.billing

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.billing.Billing
import com.dong.remna.core.domain.billing.PlanId
import com.dong.remna.core.domain.billing.PlanOffer
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The release twin of the debug `FakeBilling`: nothing can be bought.
 *
 * Step 1 has no Google Play Billing. A release build shows the paywall with "not available" until
 * step 2 replaces this class. It makes no network call, so a release build cannot reach the
 * development route that changes a plan.
 */
@Singleton
class NoBilling
@Inject
constructor() : Billing {

    override suspend fun offers(): AppResult<List<PlanOffer>> = AppResult.Failure(DomainError.BillingUnavailable)

    override suspend fun buy(plan: PlanId): AppResult<Unit> = AppResult.Failure(DomainError.BillingUnavailable)
}
