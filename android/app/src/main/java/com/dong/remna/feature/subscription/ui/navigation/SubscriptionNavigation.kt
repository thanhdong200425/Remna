package com.dong.remna.feature.subscription.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.dong.remna.feature.subscription.ui.PaywallRoute
import kotlinx.serialization.Serializable

/**
 * The paywall of Remnas Pro. It opens from the Pro banner and the Subscription row of the Profile
 * tab, and from the limit sheet. It has no nav bar.
 */
@Serializable
data object Paywall : NavKey

/**
 * @param onClose the close button of the paywall.
 * @param onPurchased the account is on Remnas Pro now. The host closes the paywall and says so.
 */
fun EntryProviderScope<NavKey>.subscriptionEntries(onClose: () -> Unit, onPurchased: () -> Unit) {
    entry<Paywall> { PaywallRoute(onClose = onClose, onPurchased = onPurchased) }
}
