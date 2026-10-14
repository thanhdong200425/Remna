package com.dong.remna.core.data.billing

import com.dong.remna.core.domain.billing.PlanId
import com.dong.remna.core.domain.billing.PlanOffer
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.Period
import java.time.format.DateTimeParseException
import java.util.Currency
import java.util.Locale

/**
 * The offer to sell for [plan], from every offer that Google returned.
 *
 * - Monthly: the offer of the base plan.
 * - Yearly: the offer with a free phase, when Google sells one to this account. Else the offer of
 *   the base plan. Google returns the trial offer only to an account that can still use it.
 *
 * Null when Google sells nothing for [plan].
 */
internal fun List<StoreOffer>.offerFor(plan: PlanId): StoreOffer? {
    val ofPlan = filter { it.basePlanId == plan.basePlanId && it.phases.isNotEmpty() }
    val basePlanOffer = ofPlan.firstOrNull { it.offerId == null } ?: ofPlan.firstOrNull()
    return when (plan) {
        PlanId.Monthly -> basePlanOffer
        PlanId.Yearly -> ofPlan.firstOrNull { it.freePhase() != null } ?: basePlanOffer
    }
}

/** The plans for the paywall. A plan that Google does not sell is left out. */
internal fun List<StoreOffer>.toPlanOffers(locale: Locale): List<PlanOffer> =
    PlanId.entries.mapNotNull { plan -> offerFor(plan)?.toPlanOffer(plan, locale) }

/**
 * The prices are the text of Google. Only the price per month of the yearly plan is computed: the
 * yearly price divided by 12, in the currency of Google.
 */
internal fun StoreOffer.toPlanOffer(plan: PlanId, locale: Locale): PlanOffer {
    val recurring = phases.last()
    return PlanOffer(
        id = plan,
        price = recurring.formattedPrice,
        pricePerMonth = when (plan) {
            PlanId.Monthly -> null
            PlanId.Yearly -> monthlyPrice(recurring.priceMicros, recurring.currencyCode, locale)
        },
        trialDays = freePhase()?.let(::freeDays),
    )
}

internal val PlanId.basePlanId: String
    get() = when (this) {
        PlanId.Monthly -> PlayProduct.MONTHLY_BASE_PLAN
        PlanId.Yearly -> PlayProduct.YEARLY_BASE_PLAN
    }

private fun StoreOffer.freePhase(): PricePhase? = phases.firstOrNull { it.priceMicros == 0L }

/**
 * The days of a free phase: the period times the number of periods. `P7D` and `P1W` are both 7.
 *
 * Null for a period with months or years. Their length in days changes with the calendar, so the
 * button would show a wrong number.
 */
internal fun freeDays(phase: PricePhase): Int? {
    val period = try {
        Period.parse(phase.billingPeriod)
    } catch (_: DateTimeParseException) {
        return null
    }
    if (period.years != 0 || period.months != 0 || period.days <= 0) return null
    return period.days * phase.cycles.coerceAtLeast(1)
}

/** Null for a currency code that Java does not know. The row then shows no price per month. */
internal fun monthlyPrice(yearlyMicros: Long, currencyCode: String, locale: Locale): String? {
    val currency = try {
        Currency.getInstance(currencyCode)
    } catch (_: IllegalArgumentException) {
        return null
    }
    val digits = currency.defaultFractionDigits.coerceAtLeast(0)
    val perMonth = BigDecimal.valueOf(yearlyMicros)
        .divide(BigDecimal.valueOf(MICROS_PER_UNIT * MONTHS_PER_YEAR), digits, RoundingMode.HALF_UP)
    val format = NumberFormat.getCurrencyInstance(locale).apply {
        this.currency = currency
        minimumFractionDigits = digits
        maximumFractionDigits = digits
    }
    return format.format(perMonth)
}

private const val MICROS_PER_UNIT = 1_000_000L
private const val MONTHS_PER_YEAR = 12L
