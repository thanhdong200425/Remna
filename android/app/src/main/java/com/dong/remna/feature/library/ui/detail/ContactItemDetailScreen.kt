@file:OptIn(ExperimentalTime::class)

package com.dong.remna.feature.library.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dong.remna.R
import com.dong.remna.core.common.CalendarLabels
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaButtonVariant
import com.dong.remna.core.designsystem.components.RemnaCard
import com.dong.remna.core.designsystem.components.RemnaIconName
import com.dong.remna.core.designsystem.components.RemnaIconRow
import com.dong.remna.core.designsystem.components.RemnaTypeBadge
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.handoff.HandOff
import com.dong.remna.core.domain.handoff.handOff
import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.ui.handoff.open
import com.dong.remna.feature.library.ui.SavedItemPreviews
import kotlinx.datetime.TimeZone
import kotlin.time.ExperimentalTime

/** The screen of a saved contact. New in step 3. It has the form of the other item screens. */
@Composable
fun ContactItemDetailRoute(itemId: String, onBack: () -> Unit, onDeleted: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel: SavedItemDetailViewModel =
        hiltViewModel<SavedItemDetailViewModel, SavedItemDetailViewModel.Factory>(
            creationCallback = { factory -> factory.create(itemId) },
        )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(viewModel) { viewModel.events.collect { onDeleted() } }

    ContactItemDetailScreen(
        uiState = uiState,
        onBack = onBack,
        onRetry = viewModel::reload,
        onToggleScreenshot = viewModel::toggleScreenshot,
        onDelete = viewModel::delete,
        onHandOff = { handOff -> viewModel.onHandOffResult(opened = context.open(handOff)) },
        modifier = modifier,
    )
}

@Composable
internal fun ContactItemDetailScreen(
    uiState: SavedItemDetailUiState,
    onBack: () -> Unit = {},
    onRetry: () -> Unit = {},
    onToggleScreenshot: () -> Unit = {},
    onDelete: () -> Unit = {},
    onHandOff: (HandOff) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var confirming by remember { mutableStateOf(false) }
    val contact = uiState.item as? SavedItem.Contact

    SavedItemDetailScaffold(
        uiState = uiState,
        title = stringResource(R.string.item_contact_title),
        loadingLabel = stringResource(R.string.item_contact_loading),
        screenshotLabel = stringResource(R.string.item_contact_screenshot_label),
        deleteLabel = stringResource(R.string.item_delete_contact),
        onBack = onBack,
        onRetry = onRetry,
        onToggleScreenshot = onToggleScreenshot,
        onDeleteClick = { confirming = true },
        modifier = modifier,
        // The same slot the event screen uses for "Open in Android Calendar". The label does not
        // change after a tap: Remnas cannot know if the user saved the contact in the form.
        secondaryAction = {
            RemnaButton(
                label = stringResource(R.string.item_add_to_contacts),
                onClick = { contact?.handOff()?.let(onHandOff) },
                variant = RemnaButtonVariant.Tonal,
                enabled = !uiState.busy,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        contact ?: return@SavedItemDetailScaffold

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            RemnaTypeBadge(kind = AnalysisKind.Contact)
            Text(text = contact.name, style = RemnaTextStyles.ItemTitle, color = RemnaColors.Heading)

            val work = listOfNotNull(contact.jobTitle, contact.company).joinToString(" · ")
            if (work.isNotEmpty()) {
                Text(text = work, style = RemnaTextStyles.Body, color = RemnaColors.Muted)
            }
        }

        // One row per phone and per email. A saved contact always has one of them.
        val rows = contact.phones.map { RemnaIconName.Phone to it } + contact.emails.map { RemnaIconName.Mail to it }
        RemnaCard(padding = 16.dp, gap = 0.dp) {
            rows.forEachIndexed { index, (icon, value) ->
                RemnaIconRow(icon = icon, primary = value, last = index == rows.lastIndex)
            }
        }

        Text(
            // The zone of the phone: this is when the user saved the contact.
            text = stringResource(
                R.string.item_saved_on,
                CalendarLabels.dateLong(contact.createdAt, TimeZone.currentSystemDefault()),
            ),
            style = RemnaTextStyles.ItemFootnote,
            color = RemnaColors.Muted,
        )
    }

    if (confirming) {
        DeleteItemDialog(
            title = stringResource(R.string.item_delete_contact_title),
            body = stringResource(R.string.item_delete_contact_body),
            onConfirm = {
                confirming = false
                onDelete()
            },
            onDismiss = { confirming = false },
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun ContactItemDetailPreview() {
    RemnaTheme {
        ContactItemDetailScreen(uiState = SavedItemDetailUiState(item = SavedItemPreviews.contact, loading = false))
    }
}
