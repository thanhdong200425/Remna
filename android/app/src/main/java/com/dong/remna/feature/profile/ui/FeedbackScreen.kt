package com.dong.remna.feature.profile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dong.remna.R
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaFormField
import com.dong.remna.core.designsystem.components.RemnaIcon
import com.dong.remna.core.designsystem.components.RemnaIconName
import com.dong.remna.core.designsystem.components.RemnaScreenHeader
import com.dong.remna.core.designsystem.components.RemnaSectionLabel
import com.dong.remna.core.designsystem.components.fieldTone
import com.dong.remna.core.designsystem.components.remnaFieldTone
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaSpacing
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.feedback.FEEDBACK_CATEGORY_FIELD
import com.dong.remna.core.domain.feedback.FEEDBACK_MESSAGE_FIELD
import com.dong.remna.core.domain.feedback.FeedbackCategory
import com.dong.remna.core.domain.feedback.MAX_FEEDBACK_CHARS
import com.dong.remna.core.ui.fieldOrErrorMessage

/**
 * @param onBack the back arrow of the header.
 * @param onSent the message was sent. The host goes back and shows a short message.
 */
@Composable
fun FeedbackRoute(
    onBack: () -> Unit,
    onSent: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FeedbackViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                FeedbackEvent.Sent -> onSent()
            }
        }
    }

    FeedbackScreen(
        uiState = uiState,
        onBack = onBack,
        onMessageChange = viewModel::onMessageChange,
        onCategoryChange = viewModel::onCategoryChange,
        onSend = viewModel::send,
        modifier = modifier,
    )
}

/**
 * Help & feedback: a type dropdown, one text field, the character count under it, and Send.
 *
 * The field takes more than the limit. The count then turns red and Send is off, so the user
 * sees what to shorten and loses no text.
 */
@Composable
internal fun FeedbackScreen(
    uiState: FeedbackUiState,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onMessageChange: (String) -> Unit = {},
    onCategoryChange: (FeedbackCategory) -> Unit = {},
    onSend: () -> Unit = {},
) {
    Column(modifier = modifier.fillMaxSize().background(RemnaColors.Background)) {
        RemnaScreenHeader(title = stringResource(R.string.profile_row_feedback), onLeadingClick = onBack)

        Column(
            verticalArrangement = Arrangement.spacedBy(RemnaSpacing.Small),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = RemnaSpacing.Medium),
        ) {
            Text(
                text = stringResource(R.string.feedback_body),
                style = RemnaTextStyles.Body,
                color = RemnaColors.Body,
                modifier = Modifier.padding(bottom = RemnaSpacing.Small),
            )
            FeedbackTypeField(
                category = uiState.category,
                enabled = !uiState.sending,
                onCategoryChange = onCategoryChange,
            )
            RemnaFormField(
                label = stringResource(R.string.feedback_label),
                value = uiState.message,
                onValueChange = onMessageChange,
                // Not `domainErrorMessage` for every failure: its network sentences end with
                // "tap Retry", and the button of this screen says Send. A refused message uses it
                // only when the server sent no field sentence.
                error = when (val error = uiState.error) {
                    is FeedbackError.Refused ->
                        error.api.fieldOrErrorMessage(FEEDBACK_MESSAGE_FIELD, FEEDBACK_CATEGORY_FIELD)

                    FeedbackError.RateLimited -> stringResource(R.string.feedback_rate_limited)

                    FeedbackError.Failed -> stringResource(R.string.feedback_failed)

                    null -> null
                },
                multiline = true,
                enabled = !uiState.sending,
            )
            Text(
                text = stringResource(R.string.feedback_count, uiState.message.length, MAX_FEEDBACK_CHARS),
                style = RemnaTextStyles.FieldNote,
                color = if (uiState.tooLong) RemnaColors.Error else RemnaColors.Muted,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        RemnaButton(
            label = stringResource(R.string.feedback_send),
            onClick = onSend,
            enabled = uiState.canSend,
            loading = uiState.sending,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(RemnaSpacing.Medium),
        )
    }
}

@Composable
private fun FeedbackTypeField(
    category: FeedbackCategory,
    enabled: Boolean,
    onCategoryChange: (FeedbackCategory) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val label = stringResource(R.string.feedback_type)

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        RemnaSectionLabel(text = label)
        Box {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(RemnaSpacing.Small),
                modifier = Modifier
                    .fillMaxWidth()
                    .fieldTone(remnaFieldTone(focused = expanded && enabled))
                    .clickable(enabled = enabled, role = Role.DropdownList) { expanded = !expanded }
                    .defaultMinSize(minHeight = 48.dp)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .semantics { contentDescription = label },
            ) {
                Text(
                    text = feedbackCategoryLabel(category),
                    style = RemnaTextStyles.FieldValue,
                    color = if (enabled) RemnaColors.Heading else RemnaColors.Muted,
                    modifier = Modifier.weight(1f),
                )
                RemnaIcon(
                    name = if (expanded) RemnaIconName.ChevronUp else RemnaIconName.ChevronDown,
                    size = 20.dp,
                    tint = RemnaColors.Muted,
                )
            }
            DropdownMenu(
                expanded = expanded && enabled,
                onDismissRequest = { expanded = false },
                modifier = Modifier.widthIn(min = 200.dp),
            ) {
                FeedbackCategory.entries.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(text = feedbackCategoryLabel(option), style = RemnaTextStyles.FieldValue)
                        },
                        onClick = {
                            expanded = false
                            onCategoryChange(option)
                        },
                        modifier = Modifier.semantics { selected = option == category },
                    )
                }
            }
        }
    }
}

@Composable
private fun feedbackCategoryLabel(category: FeedbackCategory): String = stringResource(
    when (category) {
        FeedbackCategory.Bug -> R.string.feedback_type_bug
        FeedbackCategory.Enhancement -> R.string.feedback_type_enhancement
        FeedbackCategory.Other -> R.string.feedback_type_other
    },
)

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun FeedbackScreenPreview() {
    RemnaTheme {
        FeedbackScreen(uiState = FeedbackUiState(message = "The word card shows the wrong example."))
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun FeedbackScreenFailedPreview() {
    RemnaTheme {
        FeedbackScreen(uiState = FeedbackUiState(message = "Hello", error = FeedbackError.Failed))
    }
}
