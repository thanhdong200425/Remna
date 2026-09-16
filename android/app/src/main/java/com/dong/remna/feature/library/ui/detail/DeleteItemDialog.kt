package com.dong.remna.feature.library.ui.detail

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.dong.remna.R
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaTextStyles

/**
 * The confirmation before a delete, matching `Alert.alert(...)` on both Expo detail screens.
 *
 * It always asks, and the reason is in the backend: a delete removes the item, its screenshot and
 * the analysis they came from, on the server and on disk, with no undo — and for an event it takes
 * the calendar entry with it. Nothing else in Remna destroys that much in one tap.
 */
@Composable
internal fun DeleteItemDialog(title: String, body: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title, style = RemnaTextStyles.EmptyTitle, color = RemnaColors.Heading) },
        text = { Text(text = body, style = RemnaTextStyles.Body, color = RemnaColors.Body) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = stringResource(R.string.item_delete_confirm),
                    style = RemnaTextStyles.TextButtonLabel,
                    color = RemnaColors.Error,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.item_delete_cancel),
                    style = RemnaTextStyles.TextButtonLabel,
                    color = RemnaColors.Primary,
                )
            }
        },
        containerColor = RemnaColors.Card,
        shape = RemnaRadii.CardShape,
    )
}
