package com.dong.remna.core.data.billing

import com.dong.remna.core.domain.billing.PlanId
import com.dong.remna.core.domain.billing.PlanOffer
import com.dong.remna.core.testing.StoreFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class StoreOffersTest {

    @Test
    fun `the plans have the prices of Google and the free days of the trial`() {
        val offers = StoreFixtures.allOffers.toPlanOffers(Locale.US)

        assertEquals(
            listOf(
                PlanOffer(id = PlanId.Monthly, price = "$4.99", pricePerMonth = null, trialDays = null),
                PlanOffer(id = PlanId.Yearly, price = "$29.99", pricePerMonth = "$2.50", trialDays = 7),
            ),
            offers,
        )
    }

    @Test
    fun `the yearly plan sells the trial offer when Google returns it`() {
        assertEquals(StoreFixtures.yearlyTrial, StoreFixtures.allOffers.offerFor(PlanId.Yearly))
        assertEquals(StoreFixtures.monthly, StoreFixtures.allOffers.offerFor(PlanId.Monthly))
    }

    /** Google leaves out the trial for an account that already used it. */
    @Test
    fun `with no trial the yearly plan sells the base plan offer`() {
        val discount = StoreFixtures.yearly.copy(offerId = "discount", offerToken = "token-discount")
        val offers = listOf(discount, StoreFixtures.yearly)

        assertEquals(StoreFixtures.yearly, offers.offerFor(PlanId.Yearly))
        assertNull(offers.toPlanOffers(Locale.US).single().trialDays)
    }

    @Test
    fun `a plan that Google does not sell is left out`() {
        val offers = listOf(StoreFixtures.monthly).toPlanOffers(Locale.US)

        assertEquals(listOf(PlanId.Monthly), offers.map { it.id })
    }

    @Test
    fun `the price per month is in the currency of Google`() {
        assertEquals("¥300", monthlyPrice(yearlyMicros = 3_600_000_000, currencyCode = "JPY", locale = Locale.US))
        assertEquals("$2.50", monthlyPrice(yearlyMicros = 29_990_000, currencyCode = "USD", locale = Locale.US))
        assertNull(monthlyPrice(yearlyMicros = 29_990_000, currencyCode = "XYZ1", locale = Locale.US))
    }

    @Test
    fun `free days come from days or weeks, times the cycles`() {
        fun free(period: String, cycles: Int = 1) = freeDays(
            PricePhase(
                priceMicros = 0,
                currencyCode = "USD",
                formattedPrice = "Free",
                billingPeriod = period,
                cycles = cycles,
            ),
        )

        assertEquals(7, free("P7D"))
        assertEquals(7, free("P1W"))
        assertEquals(14, free("P1W", cycles = 2))
        // A month has no fixed number of days.
        assertNull(free("P1M"))
        assertNull(free("not a period"))
    }
}
