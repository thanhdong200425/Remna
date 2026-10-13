@file:OptIn(ExperimentalTime::class)

package com.dong.remna.feature.library.ui.detail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.selection.SelectionContainer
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
import androidx.compose.ui.semantics.Role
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
import com.dong.remna.core.domain.handoff.openLinkOf
import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.ui.handoff.open
import com.dong.remna.feature.library.ui.SavedItemPreviews
import kotlinx.datetime.TimeZone
import kotlin.time.ExperimentalTime

/** The screen of a saved note. New in step 5. It has the form of the other item screens. */
@Composable
fun NoteItemDetailRoute(itemId: String, onBack: () -> Unit, onDeleted: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel: SavedItemDetailViewModel =
        hiltViewModel<SavedItemDetailViewModel, SavedItemDetailViewModel.Factory>(
            creationCallback = { factory -> factory.create(itemId) },
        )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(viewModel) { viewModel.events.collect { onDeleted() } }

    NoteItemDetailScreen(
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
internal fun NoteItemDetailScreen(
    uiState: SavedItemDetailUiState,
    onBack: () -> Unit = {},
    onRetry: () -> Unit = {},
    onToggleScreenshot: () -> Unit = {},
    onDelete: () -> Unit = {},
    onHandOff: (HandOff) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var confirming by remember { mutableStateOf(false) }
    val note = uiState.item as? SavedItem.Note

    SavedItemDetailScaffold(
        uiState = uiState,
        title = stringResource(R.string.item_note_title),
        loadingLabel = stringResource(R.string.item_note_loading),
        screenshotLabel = stringResource(R.string.item_note_screenshot_label),
        deleteLabel = stringResource(R.string.item_delete_note),
        onBack = onBack,
        onRetry = onRetry,
        onToggleScreenshot = onToggleScreenshot,
        onDeleteClick = { confirming = true },
        modifier = modifier,
        // The same slot the place screen uses for "Open in Maps". The share sheet gets the title,
        // the text and the links.
        secondaryAction = {
            RemnaButton(
                label = stringResource(R.string.item_send_to_notes_app),
                onClick = { note?.handOff()?.let(onHandOff) },
                variant = RemnaButtonVariant.Tonal,
                enabled = !uiState.busy,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        note ?: return@SavedItemDetailScaffold

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            RemnaTypeBadge(kind = AnalysisKind.Note)
            // A note with no title shows its text and its links, and no line in their place.
            note.title?.let { title ->
                Text(text = title, style = RemnaTextStyles.ItemTitle, color = RemnaColors.Heading)
            }
        }

        note.text?.let { text ->
            RemnaCard(padding = 16.dp, gap = 0.dp) {
                // The user can select a part of the text and copy it: one line of a recipe, or
                // the password and not the lines around it.
                SelectionContainer {
                    // Full width, so the card is as wide as the card of the links also for a
                    // text with short lines.
                    Text(
                        text = text,
                        style = RemnaTextStyles.DetailPrimary,
                        color = RemnaColors.Heading,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        if (note.links.isNotEmpty()) {
            val openLink = stringResource(R.string.item_open_link)
            RemnaCard(padding = 16.dp, gap = 0.dp) {
                note.links.forEachIndexed { index, link ->
                    RemnaIconRow(
                        icon = RemnaIconName.External,
                        primary = link,
                        last = index == note.links.lastIndex,
                        modifier = Modifier.clickable(
                            enabled = !uiState.busy,
                            onClickLabel = openLink,
                            role = Role.Button,
                            // Null for a value that is not a web link. Nothing opens then.
                            onClick = { openLinkOf(link)?.let(onHandOff) },
                        ),
                    )
                }
            }
        }

        Text(
            // The zone of the phone: this is when the user saved the note.
            text = stringResource(
                R.string.item_saved_on,
                CalendarLabels.dateLong(note.createdAt, TimeZone.currentSystemDefault()),
            ),
            style = RemnaTextStyles.ItemFootnote,
            color = RemnaColors.Muted,
        )
    }

    if (confirming) {
        DeleteItemDialog(
            title = stringResource(R.string.item_delete_note_title),
            body = stringResource(R.string.item_delete_note_body),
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
private fun NoteItemDetailPreview() {
    RemnaTheme {
        NoteItemDetailScreen(uiState = SavedItemDetailUiState(item = SavedItemPreviews.note, loading = false))
    }
}
