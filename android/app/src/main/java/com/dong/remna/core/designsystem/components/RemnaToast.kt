package com.dong.remna.core.designsystem.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import kotlinx.coroutines.delay

/** How long a toast stays on screen before it asks to be dismissed. */
const val REMNA_TOAST_MILLIS = 4_000L

/** Which colour and icon a [RemnaToast] uses. The text and the icon stay white. */
enum class RemnaToastTone {
    /** [RemnaColors.Error] with [RemnaIconName.Alert]. */
    Error,

    /** [RemnaColors.Success] with [RemnaIconName.Check]. */
    Success,

    /** [RemnaColors.Warning] with [RemnaIconName.Info]. Friendly, between error and success. */
    Info,
}

/** One toast. A host shows one of these at a time; the next [RemnaToastState.show] replaces it. */
data class RemnaToastMessage(val text: String, val tone: RemnaToastTone)

/**
 * Holds the one toast on screen. [show] replaces whatever is there, including a repeat of the
 * same text, and [dismiss] hides it. Remember one with [rememberRemnaToastState] and draw it
 * with [RemnaToastHost].
 */
class RemnaToastState {
    var message by mutableStateOf<RemnaToastMessage?>(null)
        private set

    /**
     * Goes up on every [show], so a second toast with the same text still starts its own timer.
     * Not part of [message]: two equal messages would otherwise look like no change.
     */
    var revision by mutableIntStateOf(0)
        private set

    fun show(message: RemnaToastMessage) {
        this.message = message
        revision++
    }

    fun dismiss() {
        message = null
    }
}

@Composable
fun rememberRemnaToastState(): RemnaToastState = remember { RemnaToastState() }

/**
 * [state]'s toast, at the top centre, below the status bar. The parent is a `Box`.
 *
 * One message at a time. [RemnaToastState.show] replaces the current one.
 */
@Composable
fun BoxScope.RemnaToastHost(state: RemnaToastState, modifier: Modifier = Modifier) {
    RemnaToastHost(
        message = state.message,
        onDismiss = state::dismiss,
        modifier = modifier,
        revision = state.revision,
    )
}

/**
 * [message], at the top centre, below the status bar. The parent is a `Box`.
 *
 * A null [message] plays the exit. The exit keeps the last text and its tone.
 */
@Composable
fun BoxScope.RemnaToastHost(
    message: RemnaToastMessage?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    revision: Int = 0,
) {
    RemnaToast(
        message = message?.text,
        tone = message?.tone ?: RemnaToastTone.Error,
        onDismiss = onDismiss,
        modifier = modifier
            .align(Alignment.TopCenter)
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        revision = revision,
    )
}

/**
 * A short message that slides in from above, stays [REMNA_TOAST_MILLIS], then calls [onDismiss].
 * The caller owns the message: it passes null to hide the toast.
 *
 * The caller places it, or uses [RemnaToastHost], which puts it at the top centre below the status
 * bar. The toast is as wide as its text, up to the width the caller allows.
 *
 * [tone] is read whenever [message] is non-null, so a tone change while the toast is visible draws
 * immediately. After [message] becomes null, the exit keeps the last text and the last tone.
 *
 * [revision] restarts the timer when it changes. [RemnaToastState] bumps it on every show, so the
 * same text shown again still starts over.
 *
 * It is a live region, so TalkBack reads the message when it appears.
 */
@Composable
fun RemnaToast(
    message: String?,
    tone: RemnaToastTone,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    revision: Int = 0,
) {
    // The exit animation still needs a text and a tone after the caller has set the message to null.
    var shownText by remember { mutableStateOf(message.orEmpty()) }
    var shownTone by remember { mutableStateOf(tone) }
    if (message != null) {
        shownText = message
        shownTone = tone
    }
    val dismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(message, tone, revision) {
        if (message != null) {
            delay(REMNA_TOAST_MILLIS)
            dismiss()
        }
    }
    AnimatedVisibility(
        visible = message != null,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .clip(RemnaRadii.CardShape)
                .background(shownTone.containerColor)
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            RemnaIcon(name = shownTone.icon, size = 20.dp, tint = RemnaColors.OnPrimary)
            Text(
                text = shownText,
                style = RemnaTextStyles.ItemBody,
                color = RemnaColors.OnPrimary,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}

/** [RemnaToast] with [RemnaToastTone.Error]. The look of the original error toast. */
@Composable
fun RemnaErrorToast(message: String?, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    RemnaToast(message = message, tone = RemnaToastTone.Error, onDismiss = onDismiss, modifier = modifier)
}

private val RemnaToastTone.containerColor: Color
    get() = when (this) {
        RemnaToastTone.Error -> RemnaColors.Error
        RemnaToastTone.Success -> RemnaColors.Success
        RemnaToastTone.Info -> RemnaColors.Warning
    }

private val RemnaToastTone.icon: RemnaIconName
    get() = when (this) {
        RemnaToastTone.Error -> RemnaIconName.Alert
        RemnaToastTone.Success -> RemnaIconName.Check
        RemnaToastTone.Info -> RemnaIconName.Info
    }

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun RemnaErrorToastPreview() {
    RemnaTheme {
        RemnaErrorToast(
            message = "Google sign-in isn't configured.",
            onDismiss = {},
            modifier = Modifier.padding(20.dp),
        )
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun RemnaToastSuccessPreview() {
    RemnaTheme {
        RemnaToast(
            message = "Account created.",
            tone = RemnaToastTone.Success,
            onDismiss = {},
            modifier = Modifier.padding(20.dp),
        )
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun RemnaToastInfoPreview() {
    RemnaTheme {
        RemnaToast(
            message = "No event in this screenshot. Try another one?",
            tone = RemnaToastTone.Info,
            onDismiss = {},
            modifier = Modifier.padding(20.dp),
        )
    }
}
