package com.dong.remna.feature.draft.ui.note

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dong.remna.R
import com.dong.remna.core.designsystem.components.RemnaActionRow
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaButtonVariant
import com.dong.remna.core.designsystem.components.RemnaCard
import com.dong.remna.core.designsystem.components.RemnaFormField
import com.dong.remna.core.designsystem.components.RemnaHeaderLeading
import com.dong.remna.core.designsystem.components.RemnaScreenHeader
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.note.NoteDraft
import com.dong.remna.core.domain.note.NoteField
import com.dong.remna.core.ui.DemoHeader
import com.dong.remna.core.ui.DemoStep
import com.dong.remna.core.ui.SampleActions
import com.dong.remna.core.ui.domainErrorMessage
import com.dong.remna.core.ui.text
import com.dong.remna.feature.draft.ui.DiscardDialog
import com.dong.remna.feature.draft.ui.switchkind.KindSwitcher

/** The review screen of a note draft. New in step 5. */
@Composable
fun ReviewNoteRoute(
    onSaved: (String) -> Unit,
    onLeft: () -> Unit,
    onBack: () -> Unit,
    onOpenSwitchKind: () -> Unit,
    onSampleFinished: (saved: Boolean, demoSteps: Int) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReviewNoteViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is ReviewNoteEvent.Saved -> onSaved(event.itemId)
                ReviewNoteEvent.Left -> onLeft()
                is ReviewNoteEvent.SampleFinished -> onSampleFinished(event.saved, DemoStep.ITEM_TOTAL)
            }
        }
    }

    ReviewNoteScreen(
        uiState = uiState,
        onBack = onBack,
        onDraftChange = viewModel::onDraftChange,
        onSave = viewModel::onSave,
        onDiscardRequest = viewModel::onDiscardRequest,
        onDiscardDismiss = viewModel::onDiscardDismiss,
        onDiscardConfirm = viewModel::onDiscardConfirm,
        onSkipDemo = viewModel::onSkipDemo,
        modifier = modifier,
        kindSwitcher = {
            KindSwitcher(
                onOpenSwitch = {
                    viewModel.onSwitchKindStarted()
                    onOpenSwitchKind()
                },
            )
        },
    )
}

@Composable
internal fun ReviewNoteScreen(
    uiState: ReviewNoteUiState,
    onBack: () -> Unit = {},
    onDraftChange: (NoteDraft) -> Unit = {},
    onSave: () -> Unit = {},
    onDiscardRequest: () -> Unit = {},
    onDiscardDismiss: () -> Unit = {},
    onDiscardConfirm: () -> Unit = {},
    onSkipDemo: () -> Unit = {},
    modifier: Modifier = Modifier,
    // The kind chips. A slot, for the same reason as on the event draft.
    kindSwitcher: @Composable () -> Unit = {},
) {
    Column(modifier = modifier.fillMaxSize().background(RemnaColors.Background)) {
        if (uiState.isSample) {
            DemoHeader(
                step = DemoStep.ReviewItem,
                title = stringResource(R.string.note_title),
                help = stringResource(R.string.demo_word_help),
                leading = RemnaHeaderLeading.Back,
                onLeadingClick = onBack,
                onSkip = onSkipDemo,
            )
        } else {
            RemnaScreenHeader(title = stringResource(R.string.note_title), onLeadingClick = onBack)
        }

        val draft = uiState.draft
        if (draft == null) {
            // No spinner: the draft comes from a DataStore read that takes one frame.
            Box(modifier = Modifier.weight(1f))
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(top = 2.dp),
            ) {
                kindSwitcher()

                RemnaCard(padding = 18.dp, gap = 14.dp) {
                    // Empty text is null, so the server stores nothing and not an empty string.
                    RemnaFormField(
                        label = stringResource(R.string.note_field_title),
                        value = draft.title.orEmpty(),
                        onValueChange = { onDraftChange(draft.copy(title = it.ifEmpty { null })) },
                        error = uiState.errors[NoteField.Title]?.text(),
                    )
                    RemnaFormField(
                        label = stringResource(R.string.note_field_text),
                        value = draft.text.orEmpty(),
                        onValueChange = { onDraftChange(draft.copy(text = it.ifEmpty { null })) },
                        error = uiState.errors[NoteField.Text]?.text(),
                        multiline = true,
                    )

                    // One field for each link the draft has, and one empty field when it has
                    // none. An emptied field stays in its place: the row numbers must not move
                    // while the user types, and the server drops an empty row.
                    val links = draft.links.rows()
                    links.forEachIndexed { index, link ->
                        RemnaFormField(
                            label = stringResource(R.string.note_field_link),
                            value = link,
                            onValueChange = { onDraftChange(draft.copy(links = links.with(index, it))) },
                            error = uiState.errors[NoteField.Link(index)]?.text(),
                            keyboardType = KeyboardType.Uri,
                        )
                    }
                }

                if (uiState.showInvalidNotice) {
                    Text(
                        text = stringResource(R.string.note_invalid),
                        style = RemnaTextStyles.Body,
                        color = RemnaColors.Error,
                    )
                }

                uiState.error?.let { error ->
                    Text(text = domainErrorMessage(error), style = RemnaTextStyles.Body, color = RemnaColors.Error)
                }
            }
        }

        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .imePadding()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
        ) {
            if (uiState.isSample) {
                SampleActions(
                    saveLabel = stringResource(R.string.sample_save),
                    onSave = onSave,
                    onDiscard = onDiscardRequest,
                    saving = uiState.saving,
                )
            } else {
                RemnaActionRow {
                    RemnaButton(
                        label = stringResource(R.string.draft_discard),
                        onClick = onDiscardRequest,
                        variant = RemnaButtonVariant.Danger,
                        enabled = !uiState.saving,
                        modifier = Modifier.weight(1f),
                    )
                    RemnaButton(
                        label = stringResource(R.string.note_save),
                        onClick = onSave,
                        loading = uiState.saving,
                        modifier = Modifier.weight(1.8f),
                    )
                }
            }
        }
    }

    if (uiState.showDiscardDialog) {
        DiscardDialog(
            hasPendingFinalization = false,
            onConfirm = onDiscardConfirm,
            onDismiss = onDiscardDismiss,
        )
    }
}

/** The fields of the links: its values, or one empty field when the note has none. */
private fun List<String>.rows(): List<String> = ifEmpty { listOf("") }

private fun List<String>.with(index: Int, value: String): List<String> = toMutableList().also { it[index] = value }

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun ReviewNoteScreenPreview() {
    RemnaTheme {
        ReviewNoteScreen(
            uiState = ReviewNoteUiState(
                draft = NoteDraft(
                    title = "Overnight oats",
                    text = "½ cup rolled oats\n½ cup milk\n1 tbsp chia seeds\nMix, then chill overnight.",
                    links = listOf("https://example.com/overnight-oats"),
                ),
            ),
        )
    }
}
