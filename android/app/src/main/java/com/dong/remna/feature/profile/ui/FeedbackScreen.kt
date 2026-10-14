package com.dong.remna.feature.profile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dong.remna.R
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaFormField
import com.dong.remna.core.designsystem.components.RemnaScreenHeader
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaSpacing
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.feedback.MAX_FEEDBACK_CHARS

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
        onSend = viewModel::send,
        modifier = modifier,
    )
}

/**
 * Help & feedback: one text field, the character count under it, and Send.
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
            RemnaFormField(
                label = stringResource(R.string.feedback_label),
                value = uiState.message,
                onValueChange = onMessageChange,
                // Not `domainErrorMessage`: its network sentences end with "tap Retry", and the
                // button of this screen says Send.
                error = when (val error = uiState.error) {
                    is FeedbackError.Refused -> error.message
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
