package com.dong.remna.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.SingletonImageLoader
import com.dong.remna.R
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaCard
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.domain.analysis.ScreenshotSource
import com.dong.remna.core.domain.analytics.AnalyticsScreen
import com.dong.remna.core.domain.onboarding.OnboardingMilestone
import com.dong.remna.core.domain.onboarding.OnboardingProgress
import com.dong.remna.feature.onboarding.ui.OnboardingViewModel
import com.dong.remna.feature.onboarding.ui.acquisition.AcquisitionScreen
import com.dong.remna.feature.onboarding.ui.acquisition.PendingAcquisitionNoteViewModel
import com.dong.remna.feature.onboarding.ui.demo.SampleDemoRoute
import com.dong.remna.feature.onboarding.ui.intro.IntroScreen

/**
 * The sign-in gate: the app needs a session.
 *
 * Every product route needs an access token, so a signed-out user sees the Sign in screen and
 * nothing else. Home opens when a session exists.
 *
 * A new install shows the three intro pages before Sign in (onboarding, 2026-10-11), then the
 * question "Where did you hear about Remnas?" (vc11, 2026-12-03), then a sample demo (2026-11-25).
 * Each shows once per install. They are skipped in two cases:
 *
 * - The app was opened from the Share Sheet. That user already found the main way into Remnas.
 * - A session existed on this phone before. Sign out must not show the intro or the demo again.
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
        onRetryRestore = viewModel::retryRestore,
        signedOut = {
            // Onboarding reads the same preferences file as the session. Do not start that
            // reader while session restoration is loading or has failed.
            val onboardingViewModel: OnboardingViewModel = hiltViewModel()
            val progress by onboardingViewModel.progress.collectAsStateWithLifecycle()
            val step = signedOutStep(progress, hasSharedScreenshot = sharedScreenshot != null)
            when (step) {
                SignedOutStep.Intro -> TrackScreen(AnalyticsScreen.Intro)
                SignedOutStep.Acquisition -> TrackScreen(AnalyticsScreen.Acquisition)
                SignedOutStep.Demo -> TrackScreen(AnalyticsScreen.SampleDemo)
                SignedOutStep.SignIn, null -> Unit
            }
            SignedOutContent(
                step = step,
                onIntroDone = { onboardingViewModel.mark(OnboardingMilestone.IntroSeen) },
            )
        },
        signedIn = {
            val onboardingViewModel: OnboardingViewModel = hiltViewModel()
            val pendingNoteViewModel: PendingAcquisitionNoteViewModel = hiltViewModel()
            LaunchedEffect(Unit) {
                onboardingViewModel.mark(OnboardingMilestone.IntroSeen)
                // The "Other" text waits for a session: POST /feedback needs one.
                pendingNoteViewModel.send()
            }
            RemnaNavDisplay(
                sharedScreenshot = sharedScreenshot,
                onSharedScreenshotHandled = onSharedScreenshotHandled,
                modifier = Modifier.fillMaxSize(),
            )
        },
        modifier = modifier,
    )
}

/** The screens a signed-out user goes through on a new install, in order. */
internal enum class SignedOutStep { Intro, Acquisition, Demo, SignIn }

/**
 * What a signed-out user sees: the intro, the acquisition question, the sample demo, then Sign in.
 *
 * @param step null while the onboarding progress is not read yet. Nothing is drawn then, so
 *   Sign in does not show for a moment before the intro.
 */
@Composable
internal fun SignedOutContent(step: SignedOutStep?, onIntroDone: () -> Unit) {
    when (step) {
        null -> Unit
        SignedOutStep.Intro -> IntroScreen(onDone = onIntroDone, modifier = Modifier.fillMaxSize())
        SignedOutStep.Acquisition -> AcquisitionScreen(modifier = Modifier.fillMaxSize())
        SignedOutStep.Demo -> SampleDemoRoute(modifier = Modifier.fillMaxSize())
        SignedOutStep.SignIn -> AuthNavDisplay(modifier = Modifier.fillMaxSize())
    }
}

/**
 * Which screen a signed-out user sees. Null means "not known yet".
 *
 * - A shared screenshot answers without the progress, so a start from the Share Sheet never waits
 *   for the read from disk. That user goes straight to Sign in: they already have a screenshot.
 * - The demo shows until [OnboardingMilestone.SamplePickerDone] is set. Leaving the demo sets it.
 *   A phone that saw the sample picker after a sign-in before this change has it too, so a user
 *   who signs out never sees the demo.
 * - The acquisition question shows only before the demo is done. A phone that finished the demo
 *   before vc11 never sees it, so the answers come from new installs only.
 */
internal fun signedOutStep(progress: OnboardingProgress?, hasSharedScreenshot: Boolean): SignedOutStep? = when {
    hasSharedScreenshot -> SignedOutStep.SignIn
    progress == null -> null
    !progress.introSeen -> SignedOutStep.Intro
    !progress.samplePickerDone && !progress.acquisitionAsked -> SignedOutStep.Acquisition
    !progress.samplePickerDone -> SignedOutStep.Demo
    else -> SignedOutStep.SignIn
}

/**
 * [RemnaSessionGate] without Hilt, so a test can give it a state.
 *
 * @param splashShowing true while the splash covers the app. The intro and the Sign in screen
 *   wait for the splash to end, and Home does not. Both set white system bar icons for their
 *   cobalt picture. The Activity resets the system bars when the splash ends, and that reset
 *   would undo the white icons of a screen that is already there.
 */
@Composable
internal fun SessionGate(
    session: SessionState,
    splashShowing: Boolean,
    signedOut: @Composable () -> Unit,
    signedIn: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onRetryRestore: () -> Unit = {},
) {
    Box(modifier = modifier.fillMaxSize().background(RemnaColors.Background), contentAlignment = Alignment.Center) {
        when (session) {
            SessionState.Loading -> if (!splashShowing) CircularProgressIndicator(color = RemnaColors.Primary)

            SessionState.RestoreFailed -> if (!splashShowing) SessionRestoreError(onRetryRestore)

            SessionState.SignedOut -> if (!splashShowing) signedOut()

            // A new user gets a new back stack and new screens. Nothing of the last user is kept.
            is SessionState.SignedIn -> key(session.userId) { signedIn() }
        }
    }
}

@Composable
private fun SessionRestoreError(onRetry: () -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.safeDrawingPadding().widthIn(
            max = 480.dp,
        ).verticalScroll(rememberScrollState()).padding(20.dp),
    ) {
        RemnaCard {
            Text(
                text = stringResource(R.string.session_restore_error_title),
                style = RemnaTextStyles.DetailPrimary,
                color = RemnaColors.Heading,
            )
            Text(
                text = stringResource(R.string.session_restore_error_body),
                style = RemnaTextStyles.EmptyBody,
                color = RemnaColors.Muted,
            )
        }
        RemnaButton(
            label = stringResource(R.string.session_restore_retry),
            onClick = onRetry,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
