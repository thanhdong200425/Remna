package com.dong.remna.core.designsystem.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

/** How long an error toast stays on screen before it asks to be dismissed. */
const val REMNA_TOAST_MILLIS = 4_000L

/**
 * A short error message that slides in from above, stays [REMNA_TOAST_MILLIS], then calls
 * [onDismiss]. The caller owns the message: it passes null to hide the toast.
 *
 * The caller places it, usually at the top centre of a `Box`, below the status bar. The toast is as
 * wide as its text, up to the width the caller allows.
 *
 * It is a live region, so TalkBack reads the message when it appears.
 */
@Composable
fun RemnaErrorToast(message: String?, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    // The exit animation still needs a text to draw after the caller has set the message to null.
    var shown by remember { mutableStateOf(message.orEmpty()) }
    if (message != null) shown = message
    val dismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(message) {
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
                .background(RemnaColors.Error)
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            RemnaIcon(name = RemnaIconName.Alert, size = 20.dp, tint = RemnaColors.OnPrimary)
            Text(
                text = shown,
                style = RemnaTextStyles.ItemBody,
                color = RemnaColors.OnPrimary,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun RemnaErrorToastPreview() {
    RemnaTheme {
        RemnaErrorToast(message = "Google sign-in isn't configured.", onDismiss = {
        }, modifier = Modifier.padding(20.dp))
    }
}
