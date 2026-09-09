package com.dong.remna.feature.intake.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.dong.remna.R
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.analysis.ScreenshotSource
import com.dong.remna.core.ui.domainErrorMessage

/**
 * The two things intake has to say from outside any screen: "this will throw away your draft" and
 * "that file could not be opened".
 *
 * Dialogs rather than a banner or a snackbar, because a share intent can arrive on a cold start
 * with no screen of Remna's own on display yet — there is nowhere to put an inline message, and the
 * replace question must be answered before anything is discarded.
 *
 * Material 3's `AlertDialog` is used as-is, unlike every other control in this app. The Expo app
 * has no dialog to port, so there is no design to match; inventing one would be inventing product
 * (`android/CLAUDE.md` → Design). The container is pulled onto Remna's palette and radius so it
 * does not read as a different app.
 */
@Composable
fun IntakeDialogs(
    uiState: IntakeUiState,
    onConfirmReplace: () -> Unit,
    onDismissReplace: () -> Unit,
    onDismissError: () -> Unit,
) {
    uiState.replaceRequest?.let { request ->
        AlertDialog(
            onDismissRequest = onDismissReplace,
            title = { Text(stringResource(R.string.replace_title), style = RemnaTextStyles.EmptyTitle) },
            text = {
                Text(
                    text = stringResource(
                        if (request.wouldDeleteCalendarEvent) {
                            R.string.replace_body_with_event
                        } else {
                            R.string.replace_body
                        },
                    ),
                    style = RemnaTextStyles.Body,
                )
            },
            confirmButton = {
                TextButton(onClick = onConfirmReplace) {
                    Text(stringResource(R.string.replace_confirm), color = RemnaColors.Error)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissReplace) {
                    Text(stringResource(R.string.replace_keep), color = RemnaColors.PrimaryInk)
                }
            },
            shape = RemnaRadii.CardShape,
            containerColor = RemnaColors.Card,
            titleContentColor = RemnaColors.Heading,
            textContentColor = RemnaColors.Body,
        )
    }

    uiState.error?.let { error ->
        AlertDialog(
            onDismissRequest = onDismissError,
            title = { Text(stringResource(R.string.intake_error_title), style = RemnaTextStyles.EmptyTitle) },
            text = { Text(text = domainErrorMessage(error), style = RemnaTextStyles.Body) },
            confirmButton = {
                TextButton(onClick = onDismissError) {
                    Text(stringResource(R.string.intake_error_dismiss), color = RemnaColors.PrimaryInk)
                }
            },
            shape = RemnaRadii.CardShape,
            containerColor = RemnaColors.Card,
            titleContentColor = RemnaColors.Heading,
            textContentColor = RemnaColors.Body,
        )
    }
}

@Preview
@Composable
private fun ReplaceDialogPreview() {
    RemnaTheme {
        IntakeDialogs(
            uiState = IntakeUiState(
                replaceRequest = ReplaceRequest(
                    source = ScreenshotSource(uri = "content://media/1"),
                    wouldDeleteCalendarEvent = true,
                ),
            ),
            onConfirmReplace = {},
            onDismissReplace = {},
            onDismissError = {},
        )
    }
}

@Preview
@Composable
private fun IntakeErrorDialogPreview() {
    RemnaTheme {
        IntakeDialogs(
            uiState = IntakeUiState(error = DomainError.UnsupportedScreenshotType),
            onConfirmReplace = {},
            onDismissReplace = {},
            onDismissError = {},
        )
    }
}
