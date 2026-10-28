package com.dong.remna.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.DpSize
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.billing.BillingErrorCodes
import com.dong.remna.core.domain.billing.PlanId
import com.dong.remna.core.domain.billing.PlanOffer
import com.dong.remna.feature.subscription.ui.PaywallScreen
import com.dong.remna.feature.subscription.ui.PaywallUiState
import com.dong.remna.support.LARGE_FONT_SCALE
import com.dong.remna.support.Screen
import com.dong.remna.support.assertTextNotCut
import com.dong.remna.support.setRemnaContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The paywall of Remnas Pro. New on 2026-10-14. */
class PaywallScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val yearly = PlanOffer(id = PlanId.Yearly, price = "$29.99", pricePerMonth = "$2.50", trialDays = 7)
    private val monthly = PlanOffer(id = PlanId.Monthly, price = "$4.99", pricePerMonth = null, trialDays = null)
    private val loaded = PaywallUiState(offers = listOf(yearly, monthly))

    /** A plan row is one node: its name, its note and its price. */
    private val yearlyRow = hasText("Yearly") and hasText("$29.99")
    private val monthlyRow = hasText("Monthly") and hasText("$4.99")

    @Test
    fun theTitleTheBenefitsAndBothPlansAreOnScreen() {
        setPaywall(loaded)

        compose.onNodeWithText("Remnas Pro").assertIsDisplayed()
        compose.onNodeWithText("Scan more every week.").assertIsDisplayed()
        compose.onNodeWithText("30 scans every week").assertIsDisplayed()
        compose.onNodeWithText("10 times the free plan").assertIsDisplayed()
        compose.onNodeWithText("Cancel anytime in Google Play").assertIsDisplayed()
        compose.onNode(yearlyRow).assertIsDisplayed()
        compose.onNode(monthlyRow).assertIsDisplayed()
        compose.onNodeWithText("Save 50%", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("$2.50 per month", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Restore purchase").assertIsDisplayed()
    }

    /** The monthly offer has no price per month, so its card says "per month" under the price. */
    @Test
    fun theMonthlyCardSaysPerMonth() {
        setPaywall(loaded)

        compose.onNodeWithText("per month", useUnmergedTree = true).assertIsDisplayed()
    }

    /** The plans are in the panel at the bottom, under the title and the benefits. */
    @Test
    fun thePlansAreUnderTheBenefits() {
        setPaywall(loaded)

        val benefitBounds = compose.onNodeWithText("Cancel anytime in Google Play").fetchSemanticsNode().boundsInRoot
        val yearlyBounds = compose.onNode(yearlyRow).fetchSemanticsNode().boundsInRoot
        assertTrue(benefitBounds.bottom < yearlyBounds.top)
    }

    @Test
    fun plansSitSideBySideAndCloseIsAtTheTopRight() {
        setPaywall(loaded)

        val yearlyBounds = compose.onNode(yearlyRow).fetchSemanticsNode().boundsInRoot
        val monthlyBounds = compose.onNode(monthlyRow).fetchSemanticsNode().boundsInRoot
        val closeBounds = compose.onNodeWithContentDescription("Close").fetchSemanticsNode().boundsInRoot
        assertEquals(yearlyBounds.top, monthlyBounds.top, 1f)
        assertEquals(yearlyBounds.bottom, monthlyBounds.bottom, 1f)
        assertTrue(yearlyBounds.right < monthlyBounds.left)
        assertTrue(closeBounds.center.x > monthlyBounds.center.x)
    }

    /** The yearly plan has the free days, so the button offers them and the line says the price after. */
    @Test
    fun theYearlyPlanIsSelectedFirstAndTheButtonOffersTheFreeDays() {
        setPaywall(loaded)

        compose.onNode(yearlyRow).assertIsSelected()
        compose.onNode(monthlyRow).assertIsNotSelected()
        compose.onNodeWithText("Try 7 days free").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText("7 days free, then $29.99 per year").assertIsDisplayed()
    }

    @Test
    fun theMonthlyPlanHasNoFreeDaysSoTheButtonSaysSubscribe() {
        setPaywall(loaded.copy(selected = PlanId.Monthly))

        compose.onNode(monthlyRow).assertIsSelected()
        compose.onNodeWithText("Subscribe").assertIsDisplayed().assertIsEnabled()
        compose.onNodeWithText("$4.99 per month").assertIsDisplayed()
        compose.onNodeWithText("Try 7 days free").assertDoesNotExist()
    }

    /** The prices are the text of the offers. The screen builds none of them. */
    @Test
    fun thePricesAreThoseOfTheOffers() {
        setPaywall(
            PaywallUiState(
                offers = listOf(
                    yearly.copy(price = "749.000 ₫", pricePerMonth = "62.400 ₫", trialDays = 3),
                    monthly.copy(price = "125.000 ₫"),
                ),
            ),
        )

        compose.onNode(hasText("Yearly") and hasText("749.000 ₫")).assertIsDisplayed()
        compose.onNodeWithText("62.400 ₫ per month", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Try 3 days free").assertIsDisplayed()
        compose.onNodeWithText("3 days free, then 749.000 ₫ per year").assertIsDisplayed()
    }

    @Test
    fun everyControlCallsBack() {
        val taps = mutableListOf<String>()
        compose.setRemnaContent {
            PaywallScreen(
                uiState = loaded,
                onClose = { taps += "close" },
                onSelect = { taps += "select $it" },
                onBuy = { taps += "buy" },
                onRestore = { taps += "restore" },
            )
        }

        compose.onNode(monthlyRow).performClick()
        compose.onNodeWithText("Try 7 days free").performClick()
        compose.onNodeWithText("Restore purchase").performClick()
        compose.onNodeWithContentDescription("Close").performClick()

        assertEquals(listOf("select Monthly", "buy", "restore", "close"), taps)
    }

    @Test
    fun nothingCanBeTappedTwiceWhileThePurchaseRuns() {
        setPaywall(loaded.copy(buying = true))

        // The button shows a spinner in place of its label.
        compose.onNodeWithText("Try 7 days free").assertDoesNotExist()
        compose.onNodeWithText("Restore purchase").assertIsNotEnabled()
        compose.onNode(monthlyRow).assertIsNotEnabled()
    }

    /** The shared network texts end with "tap Retry". This screen has no Retry button. */
    @Test
    fun aFailedPurchaseSaysSoAndTheButtonWorksAgain() {
        setPaywall(loaded.copy(error = DomainError.Network))

        compose.onNodeWithText("Something went wrong. Check your connection, then try again.").assertIsDisplayed()
        compose.onNodeWithText("Try 7 days free").assertIsEnabled()
    }

    /** Google Play is missing or sells nothing: no plan and no price, and a button that does nothing. */
    @Test
    fun aBuildWithNoBillingSaysNotAvailable() {
        setPaywall(PaywallUiState(error = DomainError.BillingUnavailable))

        compose.onNodeWithText("Remnas Pro is not available yet.").assertIsDisplayed()
        compose.onNodeWithText("Subscribe").assertIsNotEnabled()
        compose.onNodeWithText("Yearly").assertDoesNotExist()
    }

    /** Not a failure of the app: the button works again, and the user can wait or try again. */
    @Test
    fun aPendingPaymentSaysThatGooglePlayIsStillChecking() {
        setPaywall(loaded.copy(error = DomainError.PurchasePending))

        compose.onNodeWithText(PENDING).assertIsDisplayed()
        compose.onNodeWithText("Try 7 days free").assertIsEnabled()
    }

    @Test
    fun aPurchaseOfAnotherAccountSaysSo() {
        setPaywall(loaded.copy(error = otherAccount))

        compose.onNodeWithText(OTHER_ACCOUNT).assertIsDisplayed()
        // The text of the app, not the message of the server.
        compose.onNodeWithText("Conflict.").assertDoesNotExist()
    }

    @Test
    fun thePendingTextFitsANarrowPhoneAtLargeText() {
        setPaywall(
            loaded.copy(error = DomainError.PurchasePending),
            size = Screen.Compact,
            fontScale = LARGE_FONT_SCALE,
        )

        compose.onNodeWithText(PENDING).performScrollTo().assertIsDisplayed()
    }

    /** One test per text: a rule can set its content only once. A sentence wraps, so no one-line check. */
    @Test
    fun theOtherAccountTextFitsANarrowPhoneAtLargeText() {
        setPaywall(loaded.copy(error = otherAccount), size = Screen.Compact, fontScale = LARGE_FONT_SCALE)

        compose.onNodeWithText(OTHER_ACCOUNT).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun restoreWithNoPurchaseSaysSo() {
        setPaywall(loaded.copy(nothingToRestore = true))

        compose.onNodeWithText("Remnas found no purchase for this account.").assertIsDisplayed()
    }

    @Test
    fun noTextIsCutOnANarrowPhoneAtLargeText() {
        setPaywall(loaded.copy(error = DomainError.Network), size = Screen.Compact, fontScale = LARGE_FONT_SCALE)

        compose.onNodeWithText("Something went wrong. Check your connection, then try again.")
            .performScrollTo()
            .assertIsDisplayed()
        // The plans, the button and the two lines under it are in the panel, which does not scroll.
        listOf("Yearly", "Save 50%", "$29.99", "Monthly", "$4.99", "per month").forEach { label ->
            compose.onNodeWithText(label, useUnmergedTree = true).assertIsDisplayed().assertTextNotCut()
        }
        compose.onNodeWithText("Try 7 days free", useUnmergedTree = true).assertIsDisplayed().assertTextNotCut()
        compose.onNodeWithText("7 days free, then $29.99 per year").assertIsDisplayed()
        compose.onNodeWithText("Restore purchase", useUnmergedTree = true).assertIsDisplayed().assertTextNotCut()
    }

    private val otherAccount = DomainError.Api(409, BillingErrorCodes.PURCHASE_OF_ANOTHER_ACCOUNT, "Conflict.")

    private fun setPaywall(uiState: PaywallUiState, size: DpSize = Screen.Default, fontScale: Float = 1f) =
        compose.setRemnaContent(size = size, fontScale = fontScale) {
            PaywallScreen(uiState = uiState)
        }

    private companion object {
        const val PENDING = "Google Play is still checking your payment. Remnas Pro starts when it is done."
        const val OTHER_ACCOUNT = "This purchase belongs to another Remnas account."
    }
}
