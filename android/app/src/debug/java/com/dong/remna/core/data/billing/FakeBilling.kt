package com.dong.remna.core.data.billing

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.Dispatcher
import com.dong.remna.core.common.RemnaDispatcher
import com.dong.remna.core.common.flatMap
import com.dong.remna.core.common.map
import com.dong.remna.core.data.network.ConnectivityChecker
import com.dong.remna.core.data.network.apiCall
import com.dong.remna.core.domain.billing.Billing
import com.dong.remna.core.domain.billing.PlanId
import com.dong.remna.core.domain.billing.PlanOffer
import com.dong.remna.core.domain.usage.Plan
import com.dong.remna.core.domain.usage.UsageRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The billing of the debug build: a purchase with no payment. The release build binds
 * `PlayBilling`.
 *
 * Google Play has no product for the debug app id, so a developer sees the Pro state with this
 * class. The prices are fixed text, as decided on 2026-10-14. [buy] asks the development server to
 * make the user Pro, and then loads the usage again, so every screen shows the new plan.
 *
 * This is in `src/debug` and not a `BuildConfig.DEBUG` branch, for the reason of
 * `LocalNetworkAccess.kt`: the fake is not compiled into a release build at all.
 */
@Singleton
class FakeBilling
@Inject
constructor(
    private val api: DevApi,
    private val usage: UsageRepository,
    private val connectivity: ConnectivityChecker,
    @param:Dispatcher(RemnaDispatcher.IO) private val ioDispatcher: CoroutineDispatcher,
) : Billing {

    override suspend fun offers(): AppResult<List<PlanOffer>> = AppResult.Success(OFFERS)

    /** Both plans make the user Pro. The server has one Pro plan and does not know the period. */
    override suspend fun buy(plan: PlanId): AppResult<Unit> = withContext(ioDispatcher) {
        apiCall(connectivity) { api.setPlan(DevPlanDto("pro")) }
            .flatMap { usage.refresh() }
            .map { }
    }

    /** No store to ask: this only loads the plan of the account again. */
    override suspend fun restore(): AppResult<Boolean> = usage.refresh().map { it.plan == Plan.Pro }

    private companion object {
        val OFFERS = listOf(
            PlanOffer(id = PlanId.Monthly, price = "$4.99", pricePerMonth = null, trialDays = null),
            PlanOffer(id = PlanId.Yearly, price = "$29.99", pricePerMonth = "$2.50", trialDays = 7),
        )
    }
}
