package com.dong.remna.feature.draft.ui.vocabulary

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dong.remna.R
import com.dong.remna.core.common.FieldMessage
import com.dong.remna.core.designsystem.components.RemnaActionRow
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaButtonVariant
import com.dong.remna.core.designsystem.components.RemnaCard
import com.dong.remna.core.designsystem.components.RemnaChip
import com.dong.remna.core.designsystem.components.RemnaChipTone
import com.dong.remna.core.designsystem.components.RemnaFormField
import com.dong.remna.core.designsystem.components.RemnaHeaderLeading
import com.dong.remna.core.designsystem.components.RemnaScreenHeader
import com.dong.remna.core.designsystem.components.RemnaSectionLabel
import com.dong.remna.core.designsystem.components.RemnaTextButton
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.vocabulary.VocabularyCard
import com.dong.remna.core.domain.vocabulary.VocabularyField
import com.dong.remna.core.ui.DemoHeader
import com.dong.remna.core.ui.DemoStep
import com.dong.remna.core.ui.SampleActions
import com.dong.remna.core.ui.anki.AnkiOption
import com.dong.remna.core.ui.anki.AnkiViewModel
import com.dong.remna.core.ui.domainErrorMessage
import com.dong.remna.core.ui.partOfSpeechLabel
import com.dong.remna.core.ui.text
import com.dong.remna.feature.draft.ui.DiscardDialog

/** Port of `expo/src/components/vocabulary-draft-card.tsx`. */
@Composable
fun ReviewWordRoute(
    onSaved: (String) -> Unit,
    onOpenChooseWord: () -> Unit,
    onLeft: () -> Unit,
    onBack: () -> Unit,
    onSampleFinished: (saved: Boolean, demoSteps: Int) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReviewWordViewModel = hiltViewModel(),
    ankiViewModel: AnkiViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is ReviewWordEvent.Saved -> {
                    // Before the screen changes: the word screen that opens next reads this mark.
                    ankiViewModel.onWordSaved(event.itemId)
                    onSaved(event.itemId)
                }

                ReviewWordEvent.Left -> onLeft()

                ReviewWordEvent.OpenChooseWord -> onOpenChooseWord()

                is ReviewWordEvent.SampleFinished -> onSampleFinished(event.saved, DemoStep.WORD_TOTAL)
            }
        }
    }

    ReviewWordScreen(
        uiState = uiState,
        onBack = onBack,
        onCardChange = viewModel::onCardChange,
        onPartOfSpeechToggle = viewModel::onPartOfSpeechToggle,
        onChooseDifferentWord = onOpenChooseWord,
        onSave = viewModel::onSave,
        onDiscardRequest = viewModel::onDiscardRequest,
        onDiscardDismiss = viewModel::onDiscardDismiss,
        onDiscardConfirm = viewModel::onDiscardConfirm,
        onSkipDemo = viewModel::onSkipDemo,
        modifier = modifier,
        ankiOption = { AnkiOption(viewModel = ankiViewModel) },
    )
}

@Composable
internal fun ReviewWordScreen(
    uiState: ReviewWordUiState,
    onBack: () -> Unit = {},
    onCardChange: (VocabularyCard) -> Unit = {},
    onPartOfSpeechToggle: (String) -> Unit = {},
    onChooseDifferentWord: () -> Unit = {},
    onSave: () -> Unit = {},
    onDiscardRequest: () -> Unit = {},
    onDiscardDismiss: () -> Unit = {},
    onDiscardConfirm: () -> Unit = {},
    onSkipDemo: () -> Unit = {},
    modifier: Modifier = Modifier,
    ankiOption: @Composable () -> Unit = {},
) {
    Column(modifier = modifier.fillMaxSize().background(RemnaColors.Background)) {
        if (uiState.isSample) {
            DemoHeader(
                step = DemoStep.ReviewWord,
                title = stringResource(R.string.word_title),
                help = stringResource(R.string.demo_word_help),
                leading = RemnaHeaderLeading.Back,
                onLeadingClick = onBack,
                onSkip = onSkipDemo,
            )
        } else {
            RemnaScreenHeader(title = stringResource(R.string.word_title), onLeadingClick = onBack)
        }

        val card = uiState.card
        if (card == null) {
            // No spinner: the card comes from a DataStore read that resolves in one frame, and a
            // spinner that flashes for 16ms reads as a glitch. Same call as the draft screen.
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
                uiState.sourceSentence?.let { sentence -> SourceSentenceBlock(sentence) }

                RemnaCard(padding = 18.dp, gap = 14.dp) {
                    RemnaFormField(
                        label = stringResource(R.string.word_field_term),
                        value = card.term,
                        onValueChange = { onCardChange(card.copy(term = it)) },
                        error = uiState.errors[VocabularyField.Term]?.text(),
                    )
                    RemnaFormField(
                        label = stringResource(R.string.word_field_pronunciation),
                        value = card.pronunciation.orEmpty(),
                        // Empty text is null for the optional fields, so the server stores nothing
                        // rather than an empty string.
                        onValueChange = { onCardChange(card.copy(pronunciation = it.ifEmpty { null })) },
                        placeholder = stringResource(R.string.word_pronunciation_hint),
                        error = uiState.errors[VocabularyField.Pronunciation]?.text(),
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        RemnaSectionLabel(text = stringResource(R.string.word_field_part_of_speech))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            uiState.partsOfSpeech.forEach { part ->
                                RemnaChip(
                                    label = partOfSpeechLabel(part),
                                    selected = card.partOfSpeech == part,
                                    onClick = { onPartOfSpeechToggle(part) },
                                    tone = RemnaChipTone.Word,
                                )
                            }
                        }
                    }

                    RemnaFormField(
                        label = stringResource(R.string.word_field_definition),
                        value = card.definition,
                        onValueChange = { onCardChange(card.copy(definition = it)) },
                        error = uiState.errors[VocabularyField.Definition]?.text(),
                        multiline = true,
                    )
                    RemnaFormField(
                        label = stringResource(R.string.word_field_example),
                        value = card.example.orEmpty(),
                        onValueChange = { onCardChange(card.copy(example = it.ifEmpty { null })) },
                        error = uiState.errors[VocabularyField.Example]?.text(),
                        multiline = true,
                    )
                }

                // In the scroll area and not next to the buttons: the three actions below must
                // stay on screen on a narrow phone with large text. Not in the onboarding demo: a
                // sample word is made-up content, and the demo must not ask for the Anki permission.
                if (!uiState.isSample) ankiOption()

                if (uiState.showInvalidNotice) {
                    Text(
                        text = stringResource(R.string.word_invalid),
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
            RemnaTextButton(
                label = stringResource(R.string.word_choose_different),
                onClick = onChooseDifferentWord,
                enabled = !uiState.saving,
                modifier = Modifier.fillMaxWidth(),
            )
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
                        label = stringResource(R.string.word_save),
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

@Composable
private fun SourceSentenceBlock(sentence: String) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(SourceSentenceShape)
            .background(RemnaColors.SurfaceTonal)
            .padding(15.dp),
    ) {
        RemnaSectionLabel(text = stringResource(R.string.item_source_sentence))
        Text(
            text = sentence,
            style = RemnaTextStyles.ItemBody.copy(fontStyle = FontStyle.Italic),
            color = RemnaColors.Body,
        )
    }
}

/** 18dp, literal in the Expo stylesheet — between a field's 14 and a card's 22. */
private val SourceSentenceShape = RoundedCornerShape(18.dp)

private val previewCard = VocabularyCard(
    term = "skepticism",
    definition = "An attitude of doubt towards a claim or a plan.",
    partOfSpeech = "noun",
    pronunciation = "/ˈskɛptɪsɪzəm/",
    example = "Her skepticism about the schedule turned out to be right.",
)

@Preview(showBackground = true, widthDp = 360, heightDp = 900)
@Composable
private fun ReviewWordScreenPreview() {
    RemnaTheme {
        ReviewWordScreen(
            uiState = ReviewWordUiState(
                sourceSentence = "The proposal was met with considerable skepticism by the board.",
                card = previewCard,
            ),
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 900)
@Composable
private fun ReviewWordScreenInvalidPreview() {
    RemnaTheme {
        ReviewWordScreen(
            uiState = ReviewWordUiState(
                card = previewCard.copy(term = ""),
                errors = mapOf(VocabularyField.Term to FieldMessage.Key.TermRequired),
                showInvalidNotice = true,
            ),
        )
    }
}
