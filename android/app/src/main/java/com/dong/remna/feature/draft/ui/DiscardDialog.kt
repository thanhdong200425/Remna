package com.dong.remna.feature.draft.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.dong.remna.R
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaTheme

/**
 * The confirmation in front of Discard.
 *
 * New in the Compose app: Expo's Discard button throws the draft away on the tap. It asks here
 * because Discard is the only control that destroys anything — **Back does not**, deliberately,
 * since the flow survives and Home offers Resume draft. That split was decided on 2026-09-14, and
 * it is why the confirmation sits on one of the two and not both.
 *
 * Shared by all three flow screens, which is why it sits above `calendar/` and `vocabulary/`.
 *
 * [hasPendingFinalization] chooses between the two bodies, and the second is the one that earns the
 * dialog: by then a real event is sitting in the user's calendar, and discarding deletes it. The two
 * vocabulary screens always pass false — nothing they do reaches the device.
 */
@Composable
fun DiscardDialog(hasPendingFinalization: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.discard_title)) },
        text = {
            Text(
                stringResource(
                    if (hasPendingFinalization) R.string.discard_body_with_event else R.string.discard_body,
                ),
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.discard_confirm), color = RemnaColors.Error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.discard_keep)) }
        },
        containerColor = RemnaColors.Card,
    )
}

@Preview
@Composable
private fun DiscardDialogPreview() {
    RemnaTheme { DiscardDialog(hasPendingFinalization = false, onConfirm = {}, onDismiss = {}) }
}

@Preview
@Composable
private fun DiscardDialogWithEventPreview() {
    RemnaTheme { DiscardDialog(hasPendingFinalization = true, onConfirm = {}, onDismiss = {}) }
}
