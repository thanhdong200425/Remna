package com.dong.remna.feature.draft.ui.place

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.dong.remna.core.designsystem.components.RemnaTextButton
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.place.PlaceCard
import com.dong.remna.core.domain.place.PlaceDraft
import com.dong.remna.core.domain.place.PlaceField
import com.dong.remna.core.ui.DemoHeader
import com.dong.remna.core.ui.DemoStep
import com.dong.remna.core.ui.SampleActions
import com.dong.remna.core.ui.domainErrorMessage
import com.dong.remna.core.ui.text
import com.dong.remna.feature.draft.ui.CandidateRow
import com.dong.remna.feature.draft.ui.CandidateSheet
import com.dong.remna.feature.draft.ui.DiscardDialog
import com.dong.remna.feature.draft.ui.switchkind.KindSwitcher

/** The review screen of a place draft. New in step 3. */
@Composable
fun ReviewPlaceRoute(
    onSaved: (String) -> Unit,
    onLeft: () -> Unit,
    onBack: () -> Unit,
    onOpenSwitchKind: () -> Unit,
    onSampleFinished: (saved: Boolean, demoSteps: Int) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReviewPlaceViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is ReviewPlaceEvent.Saved -> onSaved(event.itemId)
                ReviewPlaceEvent.Left -> onLeft()
                is ReviewPlaceEvent.SampleFinished -> onSampleFinished(event.saved, DemoStep.PLACE_TOTAL)
            }
        }
    }

    ReviewPlaceScreen(
        uiState = uiState,
        onBack = onBack,
        onCardChange = viewModel::onCardChange,
        onChooseClick = viewModel::onChooseClick,
        onChoiceDismiss = viewModel::onChoiceDismiss,
        onCandidatePicked = viewModel::onCandidatePicked,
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
internal fun ReviewPlaceScreen(
    uiState: ReviewPlaceUiState,
    onBack: () -> Unit = {},
    onCardChange: (PlaceCard) -> Unit = {},
    onChooseClick: () -> Unit = {},
    onChoiceDismiss: () -> Unit = {},
    onCandidatePicked: (Int) -> Unit = {},
    onSave: () -> Unit = {},
    onDiscardRequest: () -> Unit = {},
    onDiscardDismiss: () -> Unit = {},
    onDiscardConfirm: () -> Unit = {},
    onSkipDemo: () -> Unit = {},
    modifier: Modifier = Modifier,
    // The kind chips. A slot, for the same reason as on the event draft: the chips have their own
    // ViewModel, and a test of this screen must not need it.
    kindSwitcher: @Composable () -> Unit = {},
) {
    Column(modifier = modifier.fillMaxSize().background(RemnaColors.Background)) {
        if (uiState.isSample) {
            DemoHeader(
                step = DemoStep.ReviewPlace,
                title = stringResource(R.string.place_title),
                help = stringResource(R.string.demo_word_help),
                leading = RemnaHeaderLeading.Back,
                onLeadingClick = onBack,
                onSkip = onSkipDemo,
            )
        } else {
            RemnaScreenHeader(title = stringResource(R.string.place_title), onLeadingClick = onBack)
        }

        val card = uiState.card
        if (card == null) {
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
                        label = stringResource(R.string.place_field_name),
                        value = card.name.orEmpty(),
                        onValueChange = { onCardChange(card.copy(name = it.ifEmpty { null })) },
                        error = uiState.errors[PlaceField.Name]?.text(),
                    )
                    RemnaFormField(
                        label = stringResource(R.string.place_field_address),
                        value = card.address.orEmpty(),
                        onValueChange = { onCardChange(card.copy(address = it.ifEmpty { null })) },
                        error = uiState.errors[PlaceField.Address]?.text(),
                        multiline = true,
                    )
                    RemnaFormField(
                        label = stringResource(R.string.place_field_note),
                        value = card.note.orEmpty(),
                        onValueChange = { onCardChange(card.copy(note = it.ifEmpty { null })) },
                        error = uiState.errors[PlaceField.Note]?.text(),
                        multiline = true,
                    )
                }

                if (uiState.showInvalidNotice) {
                    Text(
                        text = stringResource(R.string.place_invalid),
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
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .navigationBarsPadding()
                .imePadding()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
        ) {
            if (uiState.canChooseAnother) {
                RemnaTextButton(
                    label = stringResource(R.string.place_choose_different),
                    onClick = onChooseClick,
                    enabled = !uiState.saving,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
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
                        label = stringResource(R.string.place_save),
                        onClick = onSave,
                        loading = uiState.saving,
                        modifier = Modifier.weight(1.8f),
                    )
                }
            }
        }
    }

    val draft = uiState.draft
    if (uiState.showChoices && draft != null) {
        CandidateSheet(
            title = stringResource(R.string.place_choose_title),
            rows = draft.candidates.map { it.toCandidateRow() },
            selected = draft.selected,
            onChoose = onCandidatePicked,
            onDismiss = onChoiceDismiss,
        )
    }

    if (uiState.showDiscardDialog) {
        DiscardDialog(
            hasPendingFinalization = false,
            onConfirm = onDiscardConfirm,
            onDismiss = onDiscardDismiss,
        )
    }
}

/** A place in the sheet: its name, or its address when it has no name, then the address. */
internal fun PlaceCard.toCandidateRow(): CandidateRow {
    val placeName = name
    return if (placeName != null) {
        CandidateRow(title = placeName, subtitle = address)
    } else {
        CandidateRow(title = address.orEmpty(), subtitle = null)
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun ReviewPlaceScreenPreview() {
    RemnaTheme {
        ReviewPlaceScreen(
            uiState = ReviewPlaceUiState(
                draft = PlaceDraft(
                    candidates = listOf(
                        PlaceCard(name = "Cafe Lumen", address = "12 Hang Bac, Hanoi", note = "Egg coffee"),
                        PlaceCard(name = "Giang Cafe", address = "39 Nguyen Huu Huan"),
                    ),
                ),
            ),
        )
    }
}
