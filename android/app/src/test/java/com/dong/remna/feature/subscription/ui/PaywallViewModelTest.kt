package com.dong.remna.feature.subscription.ui

import app.cash.turbine.test
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.analytics.AnalyticsEvent
import com.dong.remna.core.domain.analytics.AnalyticsTracker
import com.dong.remna.core.domain.billing.BillingErrorCodes
import com.dong.remna.core.domain.billing.PlanId
import com.dong.remna.core.testing.BillingFixtures
import com.dong.remna.core.testing.ScriptedBilling
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PaywallViewModelTest {
    private val tracked = mutableListOf<AnalyticsEvent>()
    private val analytics = AnalyticsTracker { tracked.add(it) }

    private val dispatcher = StandardTestDispatcher()
    private val billing = ScriptedBilling()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the yearly plan is first, and it is selected first`() = runTest {
        val viewModel = PaywallViewModel(billing, analytics)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf(BillingFixtures.yearly, BillingFixtures.monthly), state.offers)
        assertEquals(PlanId.Yearly, state.selected)
        assertEquals(BillingFixtures.yearly, state.selectedOffer)
    }

    /** The button must always have a plan to buy. */
    @Test
    fun `with no yearly plan the first plan is selected`() = runTest {
        billing.offersResult = AppResult.Success(listOf(BillingFixtures.monthly))
        val viewModel = PaywallViewModel(billing, analytics)
        advanceUntilIdle()

        assertEquals(BillingFixtures.monthly, viewModel.uiState.value.selectedOffer)
    }

    /** Google Play is missing or sells nothing: no plan, so nothing to select and nothing to buy. */
    @Test
    fun `offers that fail show the error, and the button has no plan`() = runTest {
        billing.offersResult = AppResult.Failure(DomainError.BillingUnavailable)
        val viewModel = PaywallViewModel(billing, analytics)
        advanceUntilIdle()

        assertEquals(DomainError.BillingUnavailable, viewModel.uiState.value.error)
        assertNull(viewModel.uiState.value.selectedOffer)

        viewModel.buy()
        advanceUntilIdle()
        assertTrue(billing.bought.isEmpty())
    }

    @Test
    fun `a purchase buys the selected plan and sends Purchased`() = runTest {
        val viewModel = PaywallViewModel(billing, analytics)
        advanceUntilIdle()
        viewModel.select(PlanId.Monthly)

        viewModel.events.test {
            viewModel.buy()
            advanceUntilIdle()

            assertEquals(PaywallEvent.Purchased, awaitItem())
        }
        assertEquals(listOf(PlanId.Monthly), billing.bought)
        assertEquals(
            listOf("pro_plan_selected", "pro_purchase_started", "pro_purchase_completed"),
            tracked.map {
                it.name
            },
        )
        assertFalse(viewModel.uiState.value.buying)
    }

    @Test
    fun `the button is busy while the purchase runs, and a second tap buys nothing more`() = runTest {
        billing.buyGate = CompletableDeferred()
        val viewModel = PaywallViewModel(billing, analytics)
        advanceUntilIdle()

        viewModel.buy()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.buying)

        viewModel.buy()
        // The plan cannot change under a purchase that is on the way.
        viewModel.select(PlanId.Monthly)
        advanceUntilIdle()

        assertEquals(listOf(PlanId.Yearly), billing.bought)
        assertEquals(listOf("pro_purchase_started"), tracked.map { it.name })
        assertEquals(PlanId.Yearly, viewModel.uiState.value.selected)
    }

    @Test
    fun `a purchase that fails shows an error and enables the button again`() = runTest {
        billing.buyResult = AppResult.Failure(DomainError.Network)
        val viewModel = PaywallViewModel(billing, analytics)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.buy()
            advanceUntilIdle()

            expectNoEvents()
        }
        val state = viewModel.uiState.value
        assertEquals(DomainError.Network, state.error)
        assertFalse(state.buying)

        // The next try removes the error and can work.
        billing.buyResult = AppResult.Success(Unit)
        viewModel.buy()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.error)
        assertEquals(2, billing.bought.size)
    }

    /** The user closed the Google sheet on purpose. */
    @Test
    fun `a cancelled purchase shows no error and enables the button again`() = runTest {
        billing.buyResult = AppResult.Failure(DomainError.PurchaseCancelled)
        val viewModel = PaywallViewModel(billing, analytics)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.buy()
            advanceUntilIdle()

            expectNoEvents()
        }
        assertNull(viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.buying)
        assertEquals(listOf("pro_purchase_started", "pro_purchase_cancelled"), tracked.map { it.name })
    }

    @Test
    fun `a pending purchase keeps the paywall open and shows why`() = runTest {
        billing.buyResult = AppResult.Failure(DomainError.PurchasePending)
        val viewModel = PaywallViewModel(billing, analytics)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.buy()
            advanceUntilIdle()

            expectNoEvents()
        }
        assertEquals(DomainError.PurchasePending, viewModel.uiState.value.error)
        assertEquals(listOf("pro_purchase_started", "pro_purchase_pending"), tracked.map { it.name })
    }

    @Test
    fun `a purchase of another account shows the answer of the server`() = runTest {
        val otherAccount = DomainError.Api(409, BillingErrorCodes.PURCHASE_OF_ANOTHER_ACCOUNT, "Conflict.")
        billing.buyResult = AppResult.Failure(otherAccount)
        val viewModel = PaywallViewModel(billing, analytics)
        advanceUntilIdle()

        viewModel.buy()
        advanceUntilIdle()

        assertEquals(otherAccount, viewModel.uiState.value.error)
    }

    // --- Restore purchase -------------------------------------------------------------------------

    @Test
    fun `restore closes the paywall when the account is Pro after it`() = runTest {
        billing.restoreResult = AppResult.Success(true)
        val viewModel = PaywallViewModel(billing, analytics)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.restore()
            advanceUntilIdle()

            assertEquals(PaywallEvent.Purchased, awaitItem())
        }
        assertEquals(1, billing.restoreCalls)
        assertEquals(listOf("pro_restore_started", "pro_restore_completed"), tracked.map { it.name })
        assertFalse(viewModel.uiState.value.nothingToRestore)
    }

    @Test
    fun `restore on the free plan says that it found nothing`() = runTest {
        val viewModel = PaywallViewModel(billing, analytics)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.restore()
            advanceUntilIdle()

            expectNoEvents()
        }
        assertEquals(1, billing.restoreCalls)
        assertEquals(listOf("pro_restore_started", "pro_restore_completed"), tracked.map { it.name })
        assertTrue(viewModel.uiState.value.nothingToRestore)
        assertFalse(viewModel.uiState.value.restoring)
    }

    @Test
    fun `restore that fails shows an error`() = runTest {
        billing.restoreResult = AppResult.Failure(DomainError.Unreachable)
        val viewModel = PaywallViewModel(billing, analytics)
        advanceUntilIdle()

        viewModel.restore()
        advanceUntilIdle()

        assertEquals(DomainError.Unreachable, viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.nothingToRestore)
    }

    @Test
    fun `restore with a pending payment shows why`() = runTest {
        billing.restoreResult = AppResult.Failure(DomainError.PurchasePending)
        val viewModel = PaywallViewModel(billing, analytics)
        advanceUntilIdle()

        viewModel.restore()
        advanceUntilIdle()

        assertEquals(DomainError.PurchasePending, viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.restoring)
    }
}
