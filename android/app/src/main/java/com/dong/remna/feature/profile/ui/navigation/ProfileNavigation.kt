package com.dong.remna.feature.profile.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.dong.remna.feature.profile.ui.FeedbackRoute
import com.dong.remna.feature.profile.ui.ProfileRoute
import com.dong.remna.feature.profile.ui.UserSettingsRoute
import kotlinx.serialization.Serializable

/** The third tab of the nav bar: the account, the scan usage, and the rows to the screens below. */
@Serializable
data object Profile : NavKey

/** The name, the email, the sign-in method, Sign out and Delete account. Opens from [Profile]. */
@Serializable
data object UserSettings : NavKey

/** Help & feedback: one message to the Remnas team. Opens from [Profile]. */
@Serializable
data object Feedback : NavKey

/**
 * @param onBack the back arrow of User settings and of Help & feedback.
 * @param onOpenSettings the User settings row of the Profile tab.
 * @param onOpenFeedback the Help & feedback row.
 * @param onOpenPaywall the Pro banner, and the Subscription row on the free plan. The paywall is
 *   in another feature, so the host opens it.
 * @param onNameSaved the name was saved in User settings. The screen stays.
 * @param onFeedbackSent the message was sent. The host goes back to the Profile tab.
 */
fun EntryProviderScope<NavKey>.profileEntries(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenFeedback: () -> Unit,
    onOpenPaywall: () -> Unit,
    onNameSaved: () -> Unit,
    onFeedbackSent: () -> Unit,
) {
    entry<Profile> {
        ProfileRoute(
            onOpenSettings = onOpenSettings,
            onOpenFeedback = onOpenFeedback,
            onOpenPaywall = onOpenPaywall,
        )
    }
    entry<UserSettings> { UserSettingsRoute(onBack = onBack, onNameSaved = onNameSaved) }
    entry<Feedback> { FeedbackRoute(onBack = onBack, onSent = onFeedbackSent) }
}
