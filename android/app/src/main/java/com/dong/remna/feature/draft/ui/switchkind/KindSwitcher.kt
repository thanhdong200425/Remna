package com.dong.remna.feature.draft.ui.switchkind

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dong.remna.R
import com.dong.remna.core.designsystem.components.RemnaChip
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.analysis.KindChoices

/** The name of a kind on a chip, in the question, and in the "More" sheet. */
@StringRes
internal fun AnalysisKind.labelRes(): Int = when (this) {
    AnalysisKind.Calendar -> R.string.kind_calendar
    AnalysisKind.Vocabulary -> R.string.kind_vocabulary
    AnalysisKind.Place -> R.string.kind_place
    AnalysisKind.Contact -> R.string.kind_contact
    AnalysisKind.Task -> R.string.kind_task
    AnalysisKind.Reminder -> R.string.kind_reminder
    AnalysisKind.Note -> R.string.kind_note
}

/**
 * The kind chips, wired to their ViewModel. The draft screens place it at the top of their content.
 *
 * @param onOpenSwitch the kind the user chose is written down; open the switch screen.
 */
@Composable
fun KindSwitcher(
    onOpenSwitch: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: KindSwitcherViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                KindSwitcherEvent.OpenSwitch -> onOpenSwitch()
            }
        }
    }

    KindSwitcherContent(
        uiState = uiState,
        onKindClick = viewModel::onKindClick,
        onMoreClick = viewModel::onMoreClick,
        onMoreDismiss = viewModel::onMoreDismiss,
        onAskConfirm = viewModel::onAskConfirm,
        onAskDismiss = viewModel::onAskDismiss,
        modifier = modifier,
    )
}

/**
 * The kind the draft is on, then the kinds one tap away, then "More" for the rest.
 *
 * Draws nothing when there is no draft or the draft is locked, so a screen can always place it.
 * "More" is left out when it would open an empty list — every kind is already a chip.
 */
@Composable
internal fun KindSwitcherContent(
    uiState: KindSwitcherUiState,
    onKindClick: (AnalysisKind) -> Unit,
    onMoreClick: () -> Unit,
    onMoreDismiss: () -> Unit,
    onAskConfirm: () -> Unit,
    onAskDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val choices = uiState.choices
    if (!uiState.visible || choices == null) return

    // One child for the screen that places this, whatever is open: the screens space their
    // children, and a sheet or a dialog must not count as one more of them.
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        ) {
            // Tapping the kind the draft is already on does nothing: there is nothing to switch.
            RemnaChip(label = stringResource(choices.current.labelRes()), selected = true, onClick = {})
            choices.chips.forEach { kind ->
                RemnaChip(label = stringResource(kind.labelRes()), selected = false, onClick = { onKindClick(kind) })
            }
            if (choices.more.isNotEmpty()) {
                RemnaChip(label = stringResource(R.string.switch_kind_more), selected = false, onClick = onMoreClick)
            }
        }

        if (uiState.showMore) {
            MoreKindsSheet(kinds = choices.more, onKindClick = onKindClick, onDismiss = onMoreDismiss)
        }

        uiState.askFor?.let { kind ->
            SwitchKindDialog(kind = kind, onConfirm = onAskConfirm, onDismiss = onAskDismiss)
        }
    }
}

/** The kinds the model did not see in the screenshot. Choosing one asks it to look again. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MoreKindsSheet(kinds: List<AnalysisKind>, onKindClick: (AnalysisKind) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = RemnaColors.Background) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding(),
        ) {
            Text(
                text = stringResource(R.string.switch_kind_more_title),
                style = RemnaTextStyles.ScreenTitle,
                color = RemnaColors.Heading,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            kinds.forEach { kind ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clickable { onKindClick(kind) }
                        .padding(horizontal = 12.dp),
                ) {
                    Text(
                        text = stringResource(kind.labelRes()),
                        style = RemnaTextStyles.FieldValue,
                        color = RemnaColors.Heading,
                    )
                }
            }
        }
    }
}

/**
 * Asked only when the draft was edited. A switch replaces the draft with the model's own reading of
 * the other kind, so whatever the user typed here is gone — and unlike Back, it does not come back.
 */
@Composable
private fun SwitchKindDialog(kind: AnalysisKind, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.switch_kind_ask_title, stringResource(kind.labelRes()))) },
        text = { Text(stringResource(R.string.switch_kind_ask_body)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.switch_kind_ask_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.switch_kind_ask_keep)) }
        },
        containerColor = RemnaColors.Card,
    )
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun KindSwitcherDetectedPreview() {
    RemnaTheme {
        KindSwitcherContent(
            uiState = KindSwitcherUiState(
                choices = KindChoices(
                    current = AnalysisKind.Calendar,
                    chips = listOf(AnalysisKind.Vocabulary),
                    more = emptyList(),
                ),
                visible = true,
            ),
            onKindClick = {},
            onMoreClick = {},
            onMoreDismiss = {},
            onAskConfirm = {},
            onAskDismiss = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun KindSwitcherMorePreview() {
    RemnaTheme {
        KindSwitcherContent(
            uiState = KindSwitcherUiState(
                choices = KindChoices(
                    current = AnalysisKind.Calendar,
                    chips = emptyList(),
                    more = listOf(AnalysisKind.Vocabulary),
                ),
                visible = true,
            ),
            onKindClick = {},
            onMoreClick = {},
            onMoreDismiss = {},
            onAskConfirm = {},
            onAskDismiss = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}
