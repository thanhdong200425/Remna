package com.dong.remna.core.designsystem.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.dong.remna.R
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme

/**
 * A question before an action: a title, a body, "Cancel" and a confirm button.
 *
 * It is Material's `AlertDialog` with Remna's card, text styles and colors. Each caller gives the
 * title, the body and the confirm label, and says in its own KDoc why it asks.
 *
 * @param danger true for an action that cannot be undone: the confirm button is then red. Use
 *   [RemnaDeleteDialog] for a delete. False keeps both buttons [RemnaColors.Primary], for an action
 *   that loses nothing, like Sign out.
 */
@Composable
fun RemnaConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    danger: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title, style = RemnaTextStyles.EmptyTitle, color = RemnaColors.Heading) },
        text = { Text(text = body, style = RemnaTextStyles.Body, color = RemnaColors.Body) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = confirmLabel,
                    style = RemnaTextStyles.TextButtonLabel,
                    color = if (danger) RemnaColors.Error else RemnaColors.Primary,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.dialog_cancel),
                    style = RemnaTextStyles.TextButtonLabel,
                    color = RemnaColors.Primary,
                )
            }
        },
        containerColor = RemnaColors.Card,
        shape = RemnaRadii.CardShape,
    )
}

@Preview
@Composable
private fun RemnaConfirmDialogPreview() {
    RemnaTheme {
        RemnaConfirmDialog(
            title = "Sign out?",
            body = "You can sign in again any time. Your saved items stay in your account.",
            confirmLabel = "Sign out",
            onConfirm = {},
            onDismiss = {},
        )
    }
}
