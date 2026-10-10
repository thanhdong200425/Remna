package com.dong.remna.feature.library.ui.detail

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.dong.remna.R
import com.dong.remna.core.designsystem.components.RemnaDeleteDialog

/**
 * The confirmation before a delete, matching `Alert.alert(...)` on both Expo detail screens.
 *
 * It always asks, and the reason is in the backend: a delete removes the item, its screenshot and
 * the analysis they came from, on the server and on disk, with no undo — and for an event it takes
 * the calendar entry with it. Nothing else in Remna destroys that much in one tap.
 */
@Composable
internal fun DeleteItemDialog(title: String, body: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    RemnaDeleteDialog(
        title = title,
        body = body,
        confirmLabel = stringResource(R.string.item_delete_confirm),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}
