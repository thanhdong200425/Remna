package com.dong.remna.feature.draft.ui.contact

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
import com.dong.remna.core.designsystem.components.RemnaTextButton
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.contact.ContactCard
import com.dong.remna.core.domain.contact.ContactDraft
import com.dong.remna.core.domain.contact.ContactField
import com.dong.remna.core.ui.DemoHeader
import com.dong.remna.core.ui.DemoStep
import com.dong.remna.core.ui.SampleActions
import com.dong.remna.core.ui.domainErrorMessage
import com.dong.remna.core.ui.text
import com.dong.remna.feature.draft.ui.CandidateRow
import com.dong.remna.feature.draft.ui.CandidateSheet
import com.dong.remna.feature.draft.ui.DiscardDialog
import com.dong.remna.feature.draft.ui.switchkind.KindSwitcher

/** The review screen of a contact draft. New in step 3. */
@Composable
fun ReviewContactRoute(
    onSaved: (String) -> Unit,
    onLeft: () -> Unit,
    onBack: () -> Unit,
    onOpenSwitchKind: () -> Unit,
    onSampleFinished: (saved: Boolean, demoSteps: Int) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReviewContactViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is ReviewContactEvent.Saved -> onSaved(event.itemId)
                ReviewContactEvent.Left -> onLeft()
                is ReviewContactEvent.SampleFinished -> onSampleFinished(event.saved, DemoStep.CONTACT_TOTAL)
            }
        }
    }

    ReviewContactScreen(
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
internal fun ReviewContactScreen(
    uiState: ReviewContactUiState,
    onBack: () -> Unit = {},
    onCardChange: (ContactCard) -> Unit = {},
    onChooseClick: () -> Unit = {},
    onChoiceDismiss: () -> Unit = {},
    onCandidatePicked: (Int) -> Unit = {},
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
                step = DemoStep.ReviewContact,
                title = stringResource(R.string.contact_title),
                help = stringResource(R.string.demo_word_help),
                leading = RemnaHeaderLeading.Back,
                onLeadingClick = onBack,
                onSkip = onSkipDemo,
            )
        } else {
            RemnaScreenHeader(title = stringResource(R.string.contact_title), onLeadingClick = onBack)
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
                        label = stringResource(R.string.contact_field_name),
                        value = card.name.orEmpty(),
                        onValueChange = { onCardChange(card.copy(name = it.ifEmpty { null })) },
                        error = uiState.errors[ContactField.Name]?.text(),
                    )
                    RemnaFormField(
                        label = stringResource(R.string.contact_field_company),
                        value = card.company.orEmpty(),
                        onValueChange = { onCardChange(card.copy(company = it.ifEmpty { null })) },
                        error = uiState.errors[ContactField.Company]?.text(),
                    )
                    RemnaFormField(
                        label = stringResource(R.string.contact_field_job_title),
                        value = card.jobTitle.orEmpty(),
                        onValueChange = { onCardChange(card.copy(jobTitle = it.ifEmpty { null })) },
                        error = uiState.errors[ContactField.JobTitle]?.text(),
                    )

                    // One field for each value the draft has, and one empty field when it has
                    // none. An emptied field stays in its place: the row numbers must not move
                    // while the user types, and the server drops an empty row.
                    val phones = card.phones.rows()
                    phones.forEachIndexed { index, phone ->
                        RemnaFormField(
                            label = stringResource(R.string.contact_field_phone),
                            value = phone,
                            onValueChange = { onCardChange(card.copy(phones = phones.with(index, it))) },
                            error = uiState.errors[ContactField.Phone(index)]?.text(),
                            keyboardType = KeyboardType.Phone,
                        )
                    }
                    val emails = card.emails.rows()
                    emails.forEachIndexed { index, email ->
                        RemnaFormField(
                            label = stringResource(R.string.contact_field_email),
                            value = email,
                            onValueChange = { onCardChange(card.copy(emails = emails.with(index, it))) },
                            error = uiState.errors[ContactField.Email(index)]?.text(),
                            keyboardType = KeyboardType.Email,
                        )
                    }
                }

                if (uiState.showInvalidNotice) {
                    Text(
                        text = stringResource(R.string.contact_invalid),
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
                    label = stringResource(R.string.contact_choose_different),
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
                        label = stringResource(R.string.contact_save),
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
            title = stringResource(R.string.contact_choose_title),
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

/** The fields of a list of phones or emails: its values, or one empty field when it has none. */
private fun List<String>.rows(): List<String> = ifEmpty { listOf("") }

private fun List<String>.with(index: Int, value: String): List<String> = toMutableList().also { it[index] = value }

/** A contact in the sheet: the name, then the company or the first phone or email. */
internal fun ContactCard.toCandidateRow(): CandidateRow = CandidateRow(
    title = name.orEmpty(),
    subtitle = company ?: phones.firstOrNull { it.isNotBlank() } ?: emails.firstOrNull { it.isNotBlank() },
)

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun ReviewContactScreenPreview() {
    RemnaTheme {
        ReviewContactScreen(
            uiState = ReviewContactUiState(
                draft = ContactDraft(
                    candidates = listOf(
                        ContactCard(
                            name = "Anna Tran",
                            company = "Northwind Studio",
                            jobTitle = "Product designer",
                            phones = listOf("+84 90 555 0101", "+84 24 555 0102"),
                            emails = listOf("anna@example.com"),
                        ),
                        ContactCard(name = "Minh Le", phones = listOf("090 555 0134")),
                    ),
                ),
            ),
        )
    }
}
