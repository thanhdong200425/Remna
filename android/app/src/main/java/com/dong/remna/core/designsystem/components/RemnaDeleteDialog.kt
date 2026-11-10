package com.dong.remna.core.designsystem.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.dong.remna.core.designsystem.theme.RemnaTheme

/**
 * The question before a delete that cannot be undone.
 *
 * A [RemnaConfirmDialog] with a red confirm button. The other button is always "Cancel". Each
 * caller gives the title, the body and the confirm label, and says in its own KDoc why it asks.
 */
@Composable
fun RemnaDeleteDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    RemnaConfirmDialog(
        title = title,
        body = body,
        confirmLabel = confirmLabel,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        danger = true,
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
