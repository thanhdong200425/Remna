package com.dong.remna.feature.auth.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.dong.remna.core.domain.auth.CodePurpose
import com.dong.remna.feature.auth.ui.code.EnterCodeRoute
import com.dong.remna.feature.auth.ui.google.GoogleAccountRoute
import com.dong.remna.feature.auth.ui.password.EnterPasswordRoute
import com.dong.remna.feature.auth.ui.reset.NewPasswordRoute
import com.dong.remna.feature.auth.ui.signup.CreatePasswordRoute
import com.dong.remna.feature.auth.ui.welcome.WelcomeRoute
import kotlinx.serialization.Serializable

@Serializable
data object AuthWelcome : NavKey

@Serializable
data class AuthPassword(val email: String) : NavKey

@Serializable
data class AuthSignUp(val email: String) : NavKey

@Serializable
data class AuthGoogle(val email: String) : NavKey

@Serializable
data class AuthCode(val email: String, val purpose: CodePurpose, val resendAfterSeconds: Int) : NavKey

/** The code stays on the key so Back from this screen still has it. It is not written to DataStore. */
@Serializable
data class AuthNewPassword(val email: String, val code: String) : NavKey

fun EntryProviderScope<NavKey>.authEntries(
    onBack: () -> Unit,
    onWelcome: () -> Unit,
    onPassword: (String) -> Unit,
    onSignUp: (String) -> Unit,
    onGoogle: (String) -> Unit,
    onCode: (String, CodePurpose, Int) -> Unit,
    onNewPassword: (String, String) -> Unit,
    onSignedIn: () -> Unit,
    onInvalidCode: () -> Unit,
) {
    entry<AuthWelcome> {
        WelcomeRoute(
            onPassword = onPassword,
            onGoogleAccount = onGoogle,
            onSignUp = onSignUp,
            onSignedIn = onSignedIn,
        )
    }
    entry<AuthPassword> { key ->
        EnterPasswordRoute(
            email = key.email,
            onBack = onBack,
            onChangeEmail = onWelcome,
            onCode = { purpose, seconds -> onCode(key.email, purpose, seconds) },
            onSignedIn = onSignedIn,
        )
    }
    entry<AuthSignUp> { key ->
        CreatePasswordRoute(
            email = key.email,
            onBack = onBack,
            onChangeEmail = onWelcome,
            onCode = { seconds -> onCode(key.email, CodePurpose.Signup, seconds) },
        )
    }
    entry<AuthGoogle> { key ->
        GoogleAccountRoute(
            email = key.email,
            onBack = onBack,
            onChangeEmail = onWelcome,
            onCode = { seconds -> onCode(key.email, CodePurpose.Login, seconds) },
            onSignedIn = onSignedIn,
        )
    }
    entry<AuthCode> { key ->
        EnterCodeRoute(
            email = key.email,
            purpose = key.purpose,
            resendAfterSeconds = key.resendAfterSeconds,
            onBack = onBack,
            onDifferentEmail = onWelcome,
            onNewPassword = { code -> onNewPassword(key.email, code) },
            onSignedIn = onSignedIn,
        )
    }
    entry<AuthNewPassword> { key ->
        NewPasswordRoute(
            email = key.email,
            code = key.code,
            onBack = onBack,
            onChangeEmail = onWelcome,
            onSignedIn = onSignedIn,
            onInvalidCode = onInvalidCode,
        )
    }
}
