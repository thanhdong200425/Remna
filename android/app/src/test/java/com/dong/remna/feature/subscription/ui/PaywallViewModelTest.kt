package com.dong.remna.feature.subscription.ui

import app.cash.turbine.test
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.billing.PlanId
import com.dong.remna.core.testing.BillingFixtures
import com.dong.remna.core.testing.FakeUsageRepository
import com.dong.remna.core.testing.ScriptedBilling
import com.dong.remna.core.testing.UsageFixtures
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

    private val dispatcher = StandardTestDispatcher()
    private val billing = ScriptedBilling()
    private val usage = FakeUsageRepository(UsageFixtures.free)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the yearly plan is first, and it is selected first`() = runTest {
        val viewModel = PaywallViewModel(billing, usage)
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
        val viewModel = PaywallViewModel(billing, usage)
        advanceUntilIdle()

        assertEquals(BillingFixtures.monthly, viewModel.uiState.value.selectedOffer)
    }

    /** The release build until step 2: no plan, so nothing to select and nothing to buy. */
    @Test
    fun `offers that fail show the error, and the button has no plan`() = runTest {
        billing.offersResult = AppResult.Failure(DomainError.BillingUnavailable)
        val viewModel = PaywallViewModel(billing, usage)
        advanceUntilIdle()

        assertEquals(DomainError.BillingUnavailable, viewModel.uiState.value.error)
        assertNull(viewModel.uiState.value.selectedOffer)

        viewModel.buy()
        advanceUntilIdle()
        assertTrue(billing.bought.isEmpty())
    }

    @Test
    fun `a purchase buys the selected plan and sends Purchased`() = runTest {
        val viewModel = PaywallViewModel(billing, usage)
        advanceUntilIdle()
        viewModel.select(PlanId.Monthly)

        viewModel.events.test {
            viewModel.buy()
            advanceUntilIdle()

            assertEquals(PaywallEvent.Purchased, awaitItem())
        }
        assertEquals(listOf(PlanId.Monthly), billing.bought)
        assertFalse(viewModel.uiState.value.buying)
    }

    @Test
    fun `the button is busy while the purchase runs, and a second tap buys nothing more`() = runTest {
        billing.buyGate = CompletableDeferred()
        val viewModel = PaywallViewModel(billing, usage)
        advanceUntilIdle()

        viewModel.buy()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.buying)

        viewModel.buy()
        // The plan cannot change under a purchase that is on the way.
        viewModel.select(PlanId.Monthly)
        advanceUntilIdle()

        assertEquals(listOf(PlanId.Yearly), billing.bought)
        assertEquals(PlanId.Yearly, viewModel.uiState.value.selected)
    }

    @Test
    fun `a purchase that fails shows an error and enables the button again`() = runTest {
        billing.buyResult = AppResult.Failure(DomainError.Network)
        val viewModel = PaywallViewModel(billing, usage)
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

    // --- Restore purchase. Step 1 only loads the plan of the account again. ----------------------

    @Test
    fun `restore closes the paywall when the account is already Pro`() = runTest {
        usage.refreshResult = AppResult.Success(UsageFixtures.pro)
        val viewModel = PaywallViewModel(billing, usage)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.restore()
            advanceUntilIdle()

            assertEquals(PaywallEvent.Purchased, awaitItem())
        }
        assertFalse(viewModel.uiState.value.nothingToRestore)
    }

    @Test
    fun `restore on the free plan says that it found nothing`() = runTest {
        val viewModel = PaywallViewModel(billing, usage)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.restore()
            advanceUntilIdle()

            expectNoEvents()
        }
        assertEquals(1, usage.refreshCalls)
        assertTrue(viewModel.uiState.value.nothingToRestore)
        assertFalse(viewModel.uiState.value.restoring)
    }

    @Test
    fun `restore that fails shows an error`() = runTest {
        usage.refreshResult = AppResult.Failure(DomainError.Unreachable)
        val viewModel = PaywallViewModel(billing, usage)
        advanceUntilIdle()

        viewModel.restore()
        advanceUntilIdle()

        assertEquals(DomainError.Unreachable, viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.nothingToRestore)
    }
}
