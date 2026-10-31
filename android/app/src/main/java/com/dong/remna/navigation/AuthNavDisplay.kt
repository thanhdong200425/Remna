package com.dong.remna.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.dong.remna.feature.auth.ui.navigation.AuthCode
import com.dong.remna.feature.auth.ui.navigation.AuthGoogle
import com.dong.remna.feature.auth.ui.navigation.AuthNewPassword
import com.dong.remna.feature.auth.ui.navigation.AuthPassword
import com.dong.remna.feature.auth.ui.navigation.AuthSignUp
import com.dong.remna.feature.auth.ui.navigation.AuthWelcome
import com.dong.remna.feature.auth.ui.navigation.authEntries

/**
 * The back stack of a signed-out user. It starts at [AuthWelcome] and holds only auth screens.
 *
 * It is separate from [RemnaNavDisplay] on purpose. With one shared stack, Home would be under
 * the Sign in screen and Back would open it without a session.
 */
@Composable
fun AuthNavDisplay(modifier: Modifier = Modifier) {
    val backStack = rememberNavBackStack(AuthWelcome)
    TrackScreen(backStack.lastOrNull()?.analyticsScreen())
    NavDisplay(
        backStack = backStack,
        modifier = modifier,
        onBack = { backStack.removeLastOrNull() },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider<NavKey> {
            authEntries(
                onBack = { backStack.removeLastOrNull() },
                onWelcome = { backStack.popToAuthWelcome() },
                onPassword = { email -> backStack.add(AuthPassword(email)) },
                onSignUp = { email -> backStack.add(AuthSignUp(email)) },
                onGoogle = { email -> backStack.add(AuthGoogle(email)) },
                onCode = { email, purpose, seconds -> backStack.add(AuthCode(email, purpose, seconds)) },
                onNewPassword = { email, code -> backStack.add(AuthNewPassword(email, code)) },
                // Nothing to navigate. The session now exists, so RemnaSessionGate replaces this
                // whole display with the app.
                onSignedIn = {},
                onInvalidCode = { backStack.removeLastOrNull() },
            )
        },
    )
}

/** Change email / use a different email: back to the first screen of the stack. */
private fun NavBackStack<NavKey>.popToAuthWelcome() {
    while (size > 1) removeAt(lastIndex)
}
