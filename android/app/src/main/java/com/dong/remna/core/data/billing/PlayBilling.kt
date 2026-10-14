package com.dong.remna.core.data.billing

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.Dispatcher
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.common.RemnaDispatcher
import com.dong.remna.core.common.map
import com.dong.remna.core.data.network.ConnectivityChecker
import com.dong.remna.core.data.network.RemnaApi
import com.dong.remna.core.data.network.apiCall
import com.dong.remna.core.domain.auth.AuthRepository
import com.dong.remna.core.domain.billing.Billing
import com.dong.remna.core.domain.billing.BillingErrorCodes
import com.dong.remna.core.domain.billing.PlanId
import com.dong.remna.core.domain.billing.PlanOffer
import com.dong.remna.core.domain.usage.Plan
import com.dong.remna.core.domain.usage.UsageRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Remnas Pro with Google Play Billing. The release build binds it.
 *
 * Google sells, and the server decides. Every purchase token goes to
 * `POST /billing/google/purchases`. The server reads the purchase from Google, stores it and
 * acknowledges it. The app never makes a user Pro by itself.
 *
 * It is in `src/main`, so the unit tests and the debug build compile it. The debug build does not
 * bind it: Google Play has no product for the debug app id.
 */
@Singleton
class PlayBilling
@Inject
constructor(
    private val gateway: BillingGateway,
    private val api: RemnaApi,
    private val usage: UsageRepository,
    private val auth: AuthRepository,
    private val connectivity: ConnectivityChecker,
    @param:Dispatcher(RemnaDispatcher.IO) private val ioDispatcher: CoroutineDispatcher,
) : Billing {

    /** No plan to sell is a failure, so the paywall says so instead of showing an empty list. */
    override suspend fun offers(): AppResult<List<PlanOffer>> = when (val products = gateway.products()) {
        is AppResult.Success -> {
            val offers = products.data.toPlanOffers(Locale.getDefault())
            if (offers.isEmpty()) AppResult.Failure(DomainError.BillingUnavailable) else AppResult.Success(offers)
        }

        is AppResult.Failure -> products
    }

    /**
     * Asks Google again for the offers, so the offer token is new. Then the sheet, then the server.
     */
    override suspend fun buy(plan: PlanId): AppResult<Unit> {
        // The paywall shows only to a signed-in user, so this is a bug guard.
        val accountId = auth.user.value?.id ?: return AppResult.Failure(DomainError.BillingUnavailable)
        val offer = when (val products = gateway.products()) {
            is AppResult.Success -> products.data.offerFor(plan)
                ?: return AppResult.Failure(DomainError.BillingUnavailable)

            is AppResult.Failure -> return products
        }
        val launched = when (val result = gateway.launch(offer, accountId)) {
            is AppResult.Success -> result.data
            is AppResult.Failure -> return result
        }
        return when (launched) {
            is LaunchOutcome.Bought -> register(launched.purchase)

            LaunchOutcome.Cancelled -> AppResult.Failure(DomainError.PurchaseCancelled)

            // The purchase exists, but the server may not have it: it was made on another phone,
            // or its answer was lost. Restore sends it.
            LaunchOutcome.AlreadyOwned -> when (val restored = restore()) {
                is AppResult.Success -> if (restored.data) {
                    AppResult.Success(Unit)
                } else {
                    AppResult.Failure(
                        DomainError.Unknown(IllegalStateException("Owned in Google Play, free on the server")),
                    )
                }

                is AppResult.Failure -> restored
            }
        }
    }

    /**
     * Sends every token, also one that the server already has: the route is idempotent. A token
     * that the server refuses (4xx) does not stop the others. A failure with no answer stops all,
     * because the next token would fail the same way.
     *
     * When the account stays free, a pending payment or a purchase of another account is the
     * failure, so the paywall can say why.
     */
    override suspend fun restore(): AppResult<Boolean> {
        val purchases = when (val result = gateway.purchases()) {
            is AppResult.Success -> result.data
            is AppResult.Failure -> return result
        }
        var refusal: DomainError? = null
        for (purchase in purchases) {
            when (val posted = post(purchase.purchaseToken)) {
                is AppResult.Success -> Unit

                is AppResult.Failure -> if (posted.error.isRefusal()) {
                    if (refusal == null || posted.error.explainsFreePlan()) refusal = posted.error
                } else {
                    return posted
                }
            }
        }
        val isPro = when (val refreshed = usage.refresh()) {
            is AppResult.Success -> refreshed.data.plan == Plan.Pro
            is AppResult.Failure -> return refreshed
        }
        val reason = refusal?.takeIf { it.explainsFreePlan() }
        return if (!isPro && reason != null) AppResult.Failure(reason) else AppResult.Success(isPro)
    }

    /**
     * The server said Pro, so the purchase is a success also when the usage does not load. The
     * screens then show the new plan at the next load.
     */
    private suspend fun register(purchase: StorePurchase): AppResult<Unit> =
        when (val posted = post(purchase.purchaseToken)) {
            is AppResult.Success -> if (posted.data) {
                usage.refresh()
                AppResult.Success(Unit)
            } else if (purchase.isPending) {
                AppResult.Failure(DomainError.PurchasePending)
            } else {
                AppResult.Failure(DomainError.Unknown(IllegalStateException("The server did not accept the purchase")))
            }

            // A pending purchase is not lost when the server cannot be reached: the next session
            // sync sends it again. So the user sees the pending text, which is still true.
            is AppResult.Failure -> if (purchase.isPending && !posted.error.isOtherAccount()) {
                AppResult.Failure(DomainError.PurchasePending)
            } else {
                posted
            }
        }

    /** True when the server says Pro. 409 `PURCHASE_PENDING` becomes [DomainError.PurchasePending]. */
    private suspend fun post(purchaseToken: String): AppResult<Boolean> = withContext(ioDispatcher) {
        // Inside `apiCall`, so an unknown plan name becomes a failure and not a crash.
        val result = apiCall(connectivity) {
            when (val plan = api.registerGooglePurchase(GooglePurchaseDto(purchaseToken)).plan) {
                "pro" -> true
                "free" -> false
                else -> error("Unexpected plan: $plan")
            }
        }
        if (result is AppResult.Failure && result.error.hasCode(BillingErrorCodes.PURCHASE_PENDING)) {
            AppResult.Failure(DomainError.PurchasePending)
        } else {
            result
        }
    }
}

private fun DomainError.hasCode(code: String): Boolean = this is DomainError.Api && this.code == code

private fun DomainError.isOtherAccount(): Boolean = hasCode(BillingErrorCodes.PURCHASE_OF_ANOTHER_ACCOUNT)

/** The server answered and refused this token. Another token can still work. */
private fun DomainError.isRefusal(): Boolean =
    this == DomainError.PurchasePending || (this is DomainError.Api && status in HTTP_CLIENT_ERRORS)

/** A refusal with a text of its own on the paywall. */
private fun DomainError.explainsFreePlan(): Boolean = this == DomainError.PurchasePending || isOtherAccount()

private val HTTP_CLIENT_ERRORS = 400..499
