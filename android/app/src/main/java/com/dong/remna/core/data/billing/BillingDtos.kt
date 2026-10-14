package com.dong.remna.core.data.billing

import kotlinx.serialization.Serializable

/** The body of `POST /billing/google/purchases`. */
@Serializable
data class GooglePurchaseDto(val purchaseToken: String)

/** The answer of `POST /billing/google/purchases`: "free" or "pro". */
@Serializable
data class PurchasePlanDto(val plan: String)
