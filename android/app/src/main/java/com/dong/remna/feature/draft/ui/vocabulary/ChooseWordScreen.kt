package com.dong.remna.feature.draft.ui.vocabulary

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dong.remna.R
import com.dong.remna.core.common.segmentSentence
import com.dong.remna.core.designsystem.components.RemnaActionRow
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaButtonVariant
import com.dong.remna.core.designsystem.components.RemnaCard
import com.dong.remna.core.designsystem.components.RemnaChip
import com.dong.remna.core.designsystem.components.RemnaChipTone
import com.dong.remna.core.designsystem.components.RemnaHeaderLeading
import com.dong.remna.core.designsystem.components.RemnaScreenHeader
import com.dong.remna.core.designsystem.components.RemnaSectionLabel
import com.dong.remna.core.designsystem.components.fieldTone
import com.dong.remna.core.designsystem.components.remnaFieldTone
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaControlHeight
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.vocabulary.CandidateOrigin
import com.dong.remna.core.domain.vocabulary.VocabularyCandidate
import com.dong.remna.core.domain.vocabulary.VocabularyCard
import com.dong.remna.core.ui.DemoHeader
import com.dong.remna.core.ui.DemoStep
import com.dong.remna.core.ui.partOfSpeechLabel
import com.dong.remna.core.ui.wordLookupErrorMessage
import com.dong.remna.feature.draft.ui.DiscardDialog
import com.dong.remna.feature.draft.ui.switchkind.KindSwitcher

/**
 * Port of `expo/src/components/word-choice-screen.tsx`.
 *
 * One difference from Expo, approved with the user: Expo repeats **every** candidate as a chip under
 * the sentence, so each word is on screen twice. Here the sentence is the way to choose, and chips
 * appear only for candidates that are not in it — which is what `segmentSentence` returns
 * `unmatched` for, and which Expo computes and then ignores.
 */
@Composable
fun ChooseWordRoute(
    onOpenReview: () -> Unit,
    onLeft: () -> Unit,
    onBack: () -> Unit,
    onOpenSwitchKind: () -> Unit,
    onSampleFinished: (saved: Boolean, demoSteps: Int) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ChooseWordViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                ChooseWordEvent.OpenReview -> onOpenReview()
                ChooseWordEvent.Left -> onLeft()
                ChooseWordEvent.SampleDiscarded -> onSampleFinished(false, DemoStep.WORD_TOTAL)
            }
        }
    }

    ChooseWordScreen(
        uiState = uiState,
        onBack = onBack,
        onChoose = viewModel::onChoose,
        onTypedTermChange = viewModel::onTypedTermChange,
        onLookUp = viewModel::onLookUp,
        onContinue = viewModel::onContinue,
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
internal fun ChooseWordScreen(
    uiState: ChooseWordUiState,
    onBack: () -> Unit = {},
    onChoose: (VocabularyCandidate) -> Unit = {},
    onTypedTermChange: (String) -> Unit = {},
    onLookUp: () -> Unit = {},
    onContinue: () -> Unit = {},
    onDiscardRequest: () -> Unit = {},
    onDiscardDismiss: () -> Unit = {},
    onDiscardConfirm: () -> Unit = {},
    onSkipDemo: () -> Unit = {},
    modifier: Modifier = Modifier,
    // The kind chips. A slot, for the same reason as on the calendar draft.
    kindSwitcher: @Composable () -> Unit = {},
) {
    val lead = pluralStringResource(R.plurals.choose_word_lead, uiState.candidateCount, uiState.candidateCount)
    Column(modifier = modifier.fillMaxSize().background(RemnaColors.Background)) {
        if (uiState.isSample) {
            // The sentence that is under the header in normal use is the demo header's sentence.
            DemoHeader(
                step = DemoStep.ChooseWord,
                title = stringResource(R.string.choose_word_title),
                help = lead,
                leading = RemnaHeaderLeading.Back,
                onLeadingClick = onBack,
                onSkip = onSkipDemo,
            )
        } else {
            RemnaScreenHeader(title = stringResource(R.string.choose_word_title), onLeadingClick = onBack)
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 2.dp),
        ) {
            kindSwitcher()

            if (!uiState.isSample) {
                Text(text = lead, style = RemnaTextStyles.Body, color = RemnaColors.OnPrimarySoftMuted)
            }

            if (uiState.segments.isNotEmpty()) {
                RemnaCard {
                    HighlightedSentence(
                        segments = uiState.segments,
                        selectedTerm = uiState.selected?.card?.term,
                        onChoose = onChoose,
                    )
                }
            }

            if (uiState.unmatched.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    uiState.unmatched.forEach { candidate ->
                        RemnaChip(
                            label = candidate.card.term,
                            selected = candidate.card.term == uiState.selected?.card?.term,
                            onClick = { onChoose(candidate) },
                            tone = RemnaChipTone.Word,
                        )
                    }
                }
            }

            uiState.selected?.let { selected -> SelectedCard(selected) }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                RemnaSectionLabel(text = stringResource(R.string.choose_word_no_word))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TypedTermField(
                        value = uiState.typedTerm,
                        onValueChange = onTypedTermChange,
                        onSubmit = onLookUp,
                        modifier = Modifier.weight(1f),
                    )
                    RemnaButton(
                        label = stringResource(R.string.choose_word_look_up),
                        onClick = onLookUp,
                        variant = RemnaButtonVariant.Tonal,
                        loading = uiState.looking,
                    )
                }
            }

            uiState.termProblem?.let { problem ->
                Text(
                    text = stringResource(
                        when (problem) {
                            TermProblem.Empty -> R.string.choose_word_term_required
                            TermProblem.NotSelected -> R.string.choose_word_not_selected
                        },
                    ),
                    style = RemnaTextStyles.Body,
                    color = RemnaColors.Error,
                )
            }

            uiState.error?.let { error ->
                // The only error here is a failed lookup of a typed word.
                Text(text = wordLookupErrorMessage(error), style = RemnaTextStyles.Body, color = RemnaColors.Error)
            }
        }

        RemnaActionRow(
            modifier = Modifier
                .navigationBarsPadding()
                .imePadding()
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
        ) {
            RemnaButton(
                label = stringResource(R.string.draft_discard),
                onClick = onDiscardRequest,
                variant = RemnaButtonVariant.Danger,
                enabled = !uiState.looking,
                modifier = Modifier.weight(1f),
            )
            RemnaButton(
                label = stringResource(R.string.choose_word_continue),
                onClick = onContinue,
                enabled = uiState.canContinue,
                modifier = Modifier.weight(1.8f),
            )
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

/** The chosen word, as a preview of the card the next screen opens. */
@Composable
private fun SelectedCard(selected: VocabularyCandidate) {
    RemnaCard(gap = 10.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .clip(RemnaRadii.Pill)
                    .background(RemnaColors.SuccessSoft)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = stringResource(R.string.choose_word_selected),
                    style = RemnaTextStyles.BadgeLabel,
                    color = RemnaColors.Success,
                )
            }
            selected.card.partOfSpeech?.let { part ->
                Text(text = partOfSpeechLabel(part), style = RemnaTextStyles.FieldNote, color = RemnaColors.Muted)
            }
        }
        Text(
            text = selected.card.term,
            style = RemnaTextStyles.ItemTitle.copy(fontSize = 28.sp),
            color = RemnaColors.Heading,
        )
        Text(text = selected.card.definition, style = RemnaTextStyles.ItemBody, color = RemnaColors.Body)
    }
}

/**
 * The typed-word box.
 *
 * Not a [com.dong.remna.core.designsystem.components.RemnaFormField]: that draws a section label
 * above the box, and this field already sits under "Don't see your word?". It reuses the same tone
 * and radius so it matches the fields on the next screen.
 */
@Composable
private fun TypedTermField(
    value: String,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hint = stringResource(R.string.choose_word_type_hint)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        textStyle = RemnaTextStyles.FieldValue.copy(color = RemnaColors.Heading),
        cursorBrush = SolidColor(RemnaColors.Primary),
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
        modifier = modifier
            .fieldTone(remnaFieldTone())
            .defaultMinSize(minHeight = RemnaControlHeight.Primary)
            .padding(horizontal = 14.dp)
            .semantics { contentDescription = hint },
        decorationBox = { field ->
            Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.fillMaxWidth()) {
                if (value.isEmpty()) {
                    Text(text = hint, style = RemnaTextStyles.FieldValue, color = RemnaColors.IconMuted)
                }
                field()
            }
        },
    )
}

private val previewCandidates = listOf(
    VocabularyCandidate(
        card = VocabularyCard(term = "proposal", definition = "A plan put forward.", partOfSpeech = "noun"),
        surfaceForm = "proposal",
        origin = CandidateOrigin.Detected,
    ),
    VocabularyCandidate(
        card = VocabularyCard(
            term = "skepticism",
            definition = "An attitude of doubt towards a claim.",
            partOfSpeech = "noun",
        ),
        surfaceForm = "skepticism",
        origin = CandidateOrigin.Detected,
    ),
    VocabularyCandidate(
        card = VocabularyCard(term = "quorum", definition = "The least number of people needed."),
        surfaceForm = "quorum",
        origin = CandidateOrigin.Typed,
    ),
)

private fun previewState(selectedIndex: Int? = 1): ChooseWordUiState {
    val sentence = "The proposal was met with considerable skepticism by the board."
    val segmentation = segmentSentence(sentence, previewCandidates)
    return ChooseWordUiState(
        sourceSentence = sentence,
        segments = segmentation.segments,
        unmatched = segmentation.unmatched,
        candidateCount = previewCandidates.size,
        selected = selectedIndex?.let { previewCandidates[it] },
    )
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun ChooseWordScreenPreview() {
    RemnaTheme { ChooseWordScreen(uiState = previewState()) }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun ChooseWordScreenNothingChosenPreview() {
    RemnaTheme {
        ChooseWordScreen(
            uiState = previewState(selectedIndex = null).copy(termProblem = TermProblem.NotSelected),
        )
    }
}
