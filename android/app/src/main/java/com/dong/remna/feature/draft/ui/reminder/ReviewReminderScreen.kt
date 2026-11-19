@file:OptIn(ExperimentalTime::class)

package com.dong.remna.feature.draft.ui.reminder

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dong.remna.R
import com.dong.remna.core.common.CalendarLabels
import com.dong.remna.core.designsystem.components.RemnaActionRow
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaButtonVariant
import com.dong.remna.core.designsystem.components.RemnaCard
import com.dong.remna.core.designsystem.components.RemnaDateTimeField
import com.dong.remna.core.designsystem.components.RemnaDateTimeMode
import com.dong.remna.core.designsystem.components.RemnaFormField
import com.dong.remna.core.designsystem.components.RemnaHeaderLeading
import com.dong.remna.core.designsystem.components.RemnaScreenHeader
import com.dong.remna.core.designsystem.components.RemnaTextButton
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.reminder.ReminderCard
import com.dong.remna.core.domain.reminder.ReminderDraft
import com.dong.remna.core.domain.reminder.ReminderField
import com.dong.remna.core.ui.DemoHeader
import com.dong.remna.core.ui.DemoStep
import com.dong.remna.core.ui.SampleActions
import com.dong.remna.core.ui.domainErrorMessage
import com.dong.remna.core.ui.text
import com.dong.remna.feature.draft.ui.CandidateRow
import com.dong.remna.feature.draft.ui.CandidateSheet
import com.dong.remna.feature.draft.ui.DiscardDialog
import com.dong.remna.feature.draft.ui.calendar.RemnaDatePickerDialog
import com.dong.remna.feature.draft.ui.calendar.RemnaTimePickerDialog
import com.dong.remna.feature.draft.ui.switchkind.KindSwitcher
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/** The review screen of a reminder draft. New in step 4. */
@Composable
fun ReviewReminderRoute(
    onSaved: (String) -> Unit,
    onLeft: () -> Unit,
    onBack: () -> Unit,
    onOpenSwitchKind: () -> Unit,
    onSampleFinished: (saved: Boolean, demoSteps: Int) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReviewReminderViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is ReviewReminderEvent.Saved -> onSaved(event.itemId)
                ReviewReminderEvent.Left -> onLeft()
                is ReviewReminderEvent.SampleFinished -> onSampleFinished(event.saved, DemoStep.ITEM_TOTAL)
            }
        }
    }

    ReviewReminderScreen(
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

private enum class ReminderPicker { Date, Time }

@Composable
internal fun ReviewReminderScreen(
    uiState: ReviewReminderUiState,
    onBack: () -> Unit = {},
    onCardChange: (ReminderCard) -> Unit = {},
    onChooseClick: () -> Unit = {},
    onChoiceDismiss: () -> Unit = {},
    onCandidatePicked: (Int) -> Unit = {},
    onSave: () -> Unit = {},
    onDiscardRequest: () -> Unit = {},
    onDiscardDismiss: () -> Unit = {},
    onDiscardConfirm: () -> Unit = {},
    onSkipDemo: () -> Unit = {},
    modifier: Modifier = Modifier,
    now: LocalDateTime = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()),
    // The kind chips, a slot as on the other review screens.
    kindSwitcher: @Composable () -> Unit = {},
) {
    var openPicker by remember { mutableStateOf<ReminderPicker?>(null) }

    Column(modifier = modifier.fillMaxSize().background(RemnaColors.Background)) {
        if (uiState.isSample) {
            DemoHeader(
                step = DemoStep.ReviewItem,
                title = stringResource(R.string.reminder_title),
                help = stringResource(R.string.demo_word_help),
                leading = RemnaHeaderLeading.Back,
                onLeadingClick = onBack,
                onSkip = onSkipDemo,
            )
        } else {
            RemnaScreenHeader(title = stringResource(R.string.reminder_title), onLeadingClick = onBack)
        }

        val card = uiState.card
        if (card == null) {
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
                    RemnaFormField(
                        label = stringResource(R.string.reminder_field_title),
                        value = card.title.orEmpty(),
                        onValueChange = { onCardChange(card.copy(title = it.ifEmpty { null })) },
                        error = uiState.errors[ReminderField.Title]?.text(),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RemnaDateTimeField(
                                label = stringResource(R.string.reminder_field_date),
                                mode = RemnaDateTimeMode.Date,
                                displayValue = CalendarLabels.date(card.date),
                                onClick = { openPicker = ReminderPicker.Date },
                                error = uiState.errors[ReminderField.Date]?.text(),
                                needsReview = uiState.isPast,
                                modifier = Modifier.weight(1.4f),
                            )
                            RemnaDateTimeField(
                                label = stringResource(R.string.reminder_field_time),
                                mode = RemnaDateTimeMode.Time,
                                displayValue = CalendarLabels.time(card.time),
                                onClick = { openPicker = ReminderPicker.Time },
                                error = uiState.errors[ReminderField.Time]?.text(),
                                needsReview = uiState.isPast,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (uiState.isPast) {
                            Text(
                                text = stringResource(R.string.reminder_past),
                                style = RemnaTextStyles.Body,
                                color = RemnaColors.Warning,
                            )
                        }
                    }
                    RemnaFormField(
                        label = stringResource(R.string.reminder_field_note),
                        value = card.note.orEmpty(),
                        onValueChange = { onCardChange(card.copy(note = it.ifEmpty { null })) },
                        error = uiState.errors[ReminderField.Note]?.text(),
                        multiline = true,
                    )
                }

                if (uiState.showInvalidNotice) {
                    Text(
                        text = stringResource(R.string.reminder_invalid),
                        style = RemnaTextStyles.Body,
                        color = RemnaColors.Error,
                    )
                }

                uiState.error?.let { error ->
                    Text(text = domainErrorMessage(error), style = RemnaTextStyles.Body, color = RemnaColors.Error)
                }
            }

            when (openPicker) {
                ReminderPicker.Date -> RemnaDatePickerDialog(
                    date = card.date,
                    time = card.time,
                    now = now,
                    onPicked = { onCardChange(card.copy(date = it.toString())) },
                    onDismiss = { openPicker = null },
                )

                ReminderPicker.Time -> RemnaTimePickerDialog(
                    date = card.date,
                    time = card.time,
                    now = now,
                    onPicked = { onCardChange(card.copy(time = it.toString())) },
                    onDismiss = { openPicker = null },
                )

                null -> Unit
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
                    label = stringResource(R.string.reminder_choose_different),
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
                        label = stringResource(R.string.reminder_save),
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
            title = stringResource(R.string.reminder_choose_title),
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

/** A reminder in the sheet: its title, then its date and time. */
internal fun ReminderCard.toCandidateRow(): CandidateRow = CandidateRow(
    title = title.orEmpty(),
    subtitle = listOfNotNull(CalendarLabels.date(date), CalendarLabels.time(time))
        .joinToString(" · ")
        .ifEmpty { null },
)

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun ReviewReminderScreenPreview() {
    RemnaTheme {
        ReviewReminderScreen(
            uiState = ReviewReminderUiState(
                draft = ReminderDraft(
                    candidates = listOf(ReminderCard(title = "Call mom", date = "2026-10-12", time = "18:00")),
                    timeZone = "Asia/Ho_Chi_Minh",
                ),
            ),
        )
    }
}
