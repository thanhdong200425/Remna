package com.dong.remna.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.SingletonImageLoader
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.domain.analysis.ScreenshotSource

/**
 * The sign-in gate: the app needs a session.
 *
 * Every product route needs an access token, so a signed-out user sees the Sign in screen and
 * nothing else. Home opens when a session exists.
 *
 * A screenshot shared while signed out is not lost. [RemnaNavDisplay] is the only reader of
 * [sharedScreenshot], and it is not composed yet. The Activity keeps the share until sign-in.
 *
 * @param splashShowing see [SessionGate].
 */
@Composable
fun RemnaSessionGate(
    splashShowing: Boolean,
    modifier: Modifier = Modifier,
    sharedScreenshot: ScreenshotSource? = null,
    onSharedScreenshotHandled: () -> Unit = {},
    viewModel: SessionViewModel = hiltViewModel(),
) {
    val session by viewModel.state.collectAsStateWithLifecycle()

    // Screenshots are private. Coil keeps the ones it has shown in memory, so they are removed
    // when the session ends. Nothing is on disk: ScreenshotImage turns the disk cache off.
    val context = LocalContext.current
    LaunchedEffect(session) {
        if (session == SessionState.SignedOut) SingletonImageLoader.get(context).memoryCache?.clear()
    }

    SessionGate(
        session = session,
        splashShowing = splashShowing,
        signedOut = { AuthNavDisplay(modifier = Modifier.fillMaxSize()) },
        signedIn = {
            RemnaNavDisplay(
                sharedScreenshot = sharedScreenshot,
                onSharedScreenshotHandled = onSharedScreenshotHandled,
                modifier = Modifier.fillMaxSize(),
            )
        },
        modifier = modifier,
    )
}

/**
 * [RemnaSessionGate] without Hilt, so a test can give it a state.
 *
 * @param splashShowing true while the splash covers the app. The Sign in screen waits for the
 *   splash to end, and Home does not. The Sign in screen sets white status bar icons for its
 *   picture. The Activity resets the system bars when the splash ends, and that reset would
 *   undo the white icons of a screen that is already there.
 */
@Composable
internal fun SessionGate(
    session: SessionState,
    splashShowing: Boolean,
    signedOut: @Composable () -> Unit,
    signedIn: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The background is here for SessionState.Loading, which draws nothing of its own.
    Box(modifier = modifier.fillMaxSize().background(RemnaColors.Background)) {
        when (session) {
            SessionState.Loading -> Unit

            SessionState.SignedOut -> if (!splashShowing) signedOut()

            // A new user gets a new back stack and new screens. Nothing of the last user is kept.
            is SessionState.SignedIn -> key(session.userId) { signedIn() }
        }
    }
}
