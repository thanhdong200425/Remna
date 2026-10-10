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
 * The question before a delete that cannot be undone.
 *
 * It is Material's `AlertDialog` with Remna's card, text styles and colors. The confirm button is
 * red and the other button is always "Cancel". Each caller gives the title, the body and the
 * confirm label, and says in its own KDoc why it asks.
 */
@Composable
fun RemnaDeleteDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title, style = RemnaTextStyles.EmptyTitle, color = RemnaColors.Heading) },
        text = { Text(text = body, style = RemnaTextStyles.Body, color = RemnaColors.Body) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(text = confirmLabel, style = RemnaTextStyles.TextButtonLabel, color = RemnaColors.Error)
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
private fun RemnaDeleteDialogPreview() {
    RemnaTheme {
        RemnaDeleteDialog(
            title = "Delete vocabulary item?",
            body = "Remnas will delete the saved word and its screenshot.",
            confirmLabel = "Delete",
            onConfirm = {},
            onDismiss = {},
        )
    }
}
