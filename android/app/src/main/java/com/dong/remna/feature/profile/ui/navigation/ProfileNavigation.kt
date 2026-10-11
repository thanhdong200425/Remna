package com.dong.remna.feature.profile.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.dong.remna.feature.profile.ui.ProfileRoute
import kotlinx.serialization.Serializable

/** The third tab of the nav bar: the email, Sign out and Delete account. */
@Serializable
data object Profile : NavKey

fun EntryProviderScope<NavKey>.profileEntries(
    onHomeClick: () -> Unit,
    onLibraryClick: () -> Unit,
    onChooseScreenshotClick: () -> Unit,
) {
    entry<Profile> {
        ProfileRoute(
            onHomeClick = onHomeClick,
            onLibraryClick = onLibraryClick,
            onChooseScreenshotClick = onChooseScreenshotClick,
        )
    }
}
