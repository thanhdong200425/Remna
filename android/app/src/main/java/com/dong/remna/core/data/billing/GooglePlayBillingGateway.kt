package com.dong.remna.core.data.billing

import android.content.Context
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [BillingGateway] with the Google Play Billing Library. The only file that imports it.
 *
 * - The client connects at the first call, not at app start. When Google Play closed the
 *   connection, the next call connects again.
 * - The client has the application context. The Activity for the sheet comes from
 *   [CurrentActivity] at each purchase and is not kept.
 * - It does not acknowledge a purchase. The server does it after it stored the purchase.
 */
@Singleton
class GooglePlayBillingGateway
@Inject
constructor(
    @ApplicationContext context: Context,
    private val currentActivity: CurrentActivity,
) : BillingGateway {

    /** The answer of the sheet that is open now. Null when no sheet is open. */
    @Volatile
    private var openSheet: CompletableDeferred<SheetAnswer>? = null

    /**
     * Google calls this when a sheet closes, and also for a purchase made outside the app. A
     * purchase with no open sheet is not lost: the next session sync sends it to the server.
     */
    private val purchasesListener = PurchasesUpdatedListener { result, purchases ->
        openSheet?.complete(SheetAnswer(result, purchases.orEmpty()))
    }

    private val client: BillingClient = BillingClient.newBuilder(context)
        .setListener(purchasesListener)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .build()

    private val connectLock = Mutex()
    private val sheetLock = Mutex()

    /** The product of the last [products] call. The sheet needs this object, not only its id. */
    @Volatile
    private var lastProduct: ProductDetails? = null

    override suspend fun products(): AppResult<List<StoreOffer>> = withClient {
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(PlayProduct.ID)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build(),
                ),
            )
            .build()
        val answer = client.queryProductDetails(params)
        if (answer.billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
            return@withClient AppResult.Failure(answer.billingResult.toDomainError())
        }
        val product = answer.productDetailsList.orEmpty().firstOrNull { it.productId == PlayProduct.ID }
            ?: return@withClient AppResult.Failure(DomainError.BillingUnavailable)
        lastProduct = product
        AppResult.Success(product.subscriptionOfferDetails.orEmpty().map { it.toStoreOffer() })
    }

    override suspend fun launch(offer: StoreOffer, accountId: String): AppResult<LaunchOutcome> = withClient {
        val activity = currentActivity.get() ?: return@withClient AppResult.Failure(DomainError.BillingUnavailable)
        val product = lastProduct ?: return@withClient AppResult.Failure(DomainError.BillingUnavailable)
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(product)
                        .setOfferToken(offer.offerToken)
                        .build(),
                ),
            )
            .setObfuscatedAccountId(accountId)
            .build()

        // One sheet at a time: the listener has one answer slot.
        sheetLock.withLock {
            val answer = CompletableDeferred<SheetAnswer>()
            openSheet = answer
            try {
                // Google wants the main thread for this call. runOnUiThread runs it at once when
                // the caller is already on the main thread.
                val started = CompletableDeferred<BillingResult>()
                activity.runOnUiThread {
                    try {
                        started.complete(client.launchBillingFlow(activity, params))
                    } catch (e: RuntimeException) {
                        started.completeExceptionally(e)
                    }
                }
                val start = started.await()
                if (start.responseCode != BillingClient.BillingResponseCode.OK) {
                    return@withClient start.toOutcome(emptyList())
                }
                val closed = answer.await()
                closed.result.toOutcome(closed.purchases)
            } finally {
                openSheet = null
            }
        }
    }

    override suspend fun purchases(): AppResult<List<StorePurchase>> = withClient {
        val params = QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()
        val answer = client.queryPurchasesAsync(params)
        if (answer.billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
            return@withClient AppResult.Failure(answer.billingResult.toDomainError())
        }
        AppResult.Success(answer.purchasesList.filter { PlayProduct.ID in it.products }.map { it.toStorePurchase() })
    }

    /** Connects when needed, then runs [block]. An exception of the library becomes a failure. */
    private suspend fun <T> withClient(block: suspend () -> AppResult<T>): AppResult<T> = try {
        when (val connected = connect()) {
            is AppResult.Success -> block()
            is AppResult.Failure -> connected
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        AppResult.Failure(DomainError.Unknown(e))
    }

    /**
     * `isReady` is false before the first connection and after Google Play closed it. Both cases
     * start a new connection. The lock stops two calls from starting two connections.
     */
    private suspend fun connect(): AppResult<Unit> = connectLock.withLock {
        if (client.isReady) return@withLock AppResult.Success(Unit)
        val setup = CompletableDeferred<BillingResult?>()
        client.startConnection(
            object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    setup.complete(result)
                }

                // Also called later, after a successful setup. Then complete() does nothing,
                // and the next call sees isReady = false.
                override fun onBillingServiceDisconnected() {
                    setup.complete(null)
                }
            },
        )
        val result = withTimeoutOrNull(CONNECT_TIMEOUT_MILLIS) { setup.await() }
        when {
            result == null -> AppResult.Failure(DomainError.BillingUnavailable)
            result.responseCode == BillingClient.BillingResponseCode.OK -> AppResult.Success(Unit)
            else -> AppResult.Failure(result.toDomainError())
        }
    }

    private class SheetAnswer(val result: BillingResult, val purchases: List<Purchase>)

    private companion object {
        const val CONNECT_TIMEOUT_MILLIS = 10_000L
    }
}

private fun BillingResult.toOutcome(purchases: List<Purchase>): AppResult<LaunchOutcome> = when (responseCode) {
    BillingClient.BillingResponseCode.OK -> {
        val purchase = purchases.firstOrNull { PlayProduct.ID in it.products }
        if (purchase != null) {
            AppResult.Success(LaunchOutcome.Bought(purchase.toStorePurchase()))
        } else {
            AppResult.Failure(DomainError.Unknown(IllegalStateException("Google Play answered OK with no purchase")))
        }
    }

    BillingClient.BillingResponseCode.USER_CANCELED -> AppResult.Success(LaunchOutcome.Cancelled)

    BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> AppResult.Success(LaunchOutcome.AlreadyOwned)

    else -> AppResult.Failure(toDomainError())
}

/** The debug message of Google goes only into [DomainError.Unknown], which no screen shows. */
private fun BillingResult.toDomainError(): DomainError = when (responseCode) {
    // Google Play could not reach its server, or lost the connection. The user can try again.
    BillingClient.BillingResponseCode.NETWORK_ERROR,
    BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
    BillingClient.BillingResponseCode.SERVICE_DISCONNECTED,
    -> DomainError.Network

    // This phone or this account cannot buy the product.
    BillingClient.BillingResponseCode.BILLING_UNAVAILABLE,
    BillingClient.BillingResponseCode.FEATURE_NOT_SUPPORTED,
    BillingClient.BillingResponseCode.ITEM_UNAVAILABLE,
    -> DomainError.BillingUnavailable

    else -> DomainError.Unknown(IllegalStateException("Google Play Billing $responseCode: $debugMessage"))
}

private fun Purchase.toStorePurchase() = StorePurchase(
    purchaseToken = purchaseToken,
    isPending = purchaseState == Purchase.PurchaseState.PENDING,
)

private fun ProductDetails.SubscriptionOfferDetails.toStoreOffer() = StoreOffer(
    basePlanId = basePlanId,
    offerId = offerId,
    offerToken = offerToken,
    phases = pricingPhases.pricingPhaseList.map { phase ->
        PricePhase(
            priceMicros = phase.priceAmountMicros,
            currencyCode = phase.priceCurrencyCode,
            formattedPrice = phase.formattedPrice,
            billingPeriod = phase.billingPeriod,
            cycles = phase.billingCycleCount,
        )
    },
)
