package com.dong.remna.core.ui.anki

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dong.remna.R
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaButtonVariant
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaControlHeight
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.anki.AnkiAvailability
import com.dong.remna.core.domain.anki.AnkiDeck

/**
 * "Send to Anki", for the screen of one saved word.
 *
 * Unlike the switch of the review screen, this one is always drawn. A user with no AnkiDroid learns
 * here that Remnas can send words to Anki, and how to get it.
 */
@Composable
fun SendToAnki(viewModel: AnkiViewModel, modifier: Modifier = Modifier) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    AnkiSteps(viewModel = viewModel, uiState = uiState)

    SendToAnkiContent(
        uiState = uiState,
        onSendClick = viewModel::onSendClick,
        onDeckClick = viewModel::onDeckClick,
        onOpenSettings = { context.openAppSettings() },
        modifier = modifier,
    )

    if (uiState.showInstallDialog) {
        AnkiInstallDialog(
            onInstall = {
                viewModel.onInstallDismiss()
                context.openAnkiDroidInStore()
            },
            onDismiss = viewModel::onInstallDismiss,
        )
    }
}

@Composable
internal fun SendToAnkiContent(
    uiState: AnkiUiState,
    onSendClick: () -> Unit = {},
    onDeckClick: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = modifier.fillMaxWidth()) {
        if (uiState.send == AnkiSend.Sent) {
            // Not a button: there is nothing left to do with a word that is in Anki.
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().height(44.dp)) {
                Text(
                    text = stringResource(R.string.anki_sent),
                    style = RemnaTextStyles.TextButtonLabel,
                    color = RemnaColors.Success,
                )
            }
            return@Column
        }

        AnkiNotice(uiState = uiState, onOpenSettings = onOpenSettings, modifier = Modifier.padding(bottom = 4.dp))

        RemnaButton(
            label = stringResource(R.string.anki_send),
            onClick = onSendClick,
            variant = RemnaButtonVariant.Tonal,
            loading = uiState.send == AnkiSend.Sending,
            height = RemnaControlHeight.Secondary,
            modifier = Modifier.fillMaxWidth(),
        )

        val deck = uiState.deck
        if (deck != null && uiState.availability == AnkiAvailability.Ready && uiState.send == AnkiSend.Idle) {
            AnkiDeckLine(deck = deck, onChangeClick = onDeckClick)
        }
    }
}

/** In the form of the delete dialog of this screen: a title, one sentence, two text buttons. */
@Composable
internal fun AnkiInstallDialog(onInstall: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.anki_not_installed_title),
                style = RemnaTextStyles.EmptyTitle,
                color = RemnaColors.Heading,
            )
        },
        text = {
            Text(
                text = stringResource(R.string.anki_not_installed_body),
                style = RemnaTextStyles.Body,
                color = RemnaColors.Body,
            )
        },
        confirmButton = {
            TextButton(onClick = onInstall) {
                Text(
                    text = stringResource(R.string.anki_get),
                    style = RemnaTextStyles.TextButtonLabel,
                    color = RemnaColors.Primary,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.anki_not_now),
                    style = RemnaTextStyles.TextButtonLabel,
                    color = RemnaColors.Primary,
                )
            }
        },
        containerColor = RemnaColors.Card,
        shape = RemnaRadii.CardShape,
    )
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun SendToAnkiReadyPreview() {
    RemnaTheme {
        SendToAnkiContent(
            uiState = AnkiUiState(availability = AnkiAvailability.Ready, deck = AnkiDeck(1, "Default")),
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun SendToAnkiSentPreview() {
    RemnaTheme {
        SendToAnkiContent(
            uiState = AnkiUiState(availability = AnkiAvailability.Ready, send = AnkiSend.Sent),
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun SendToAnkiFailedPreview() {
    RemnaTheme {
        SendToAnkiContent(
            uiState = AnkiUiState(
                availability = AnkiAvailability.Ready,
                deck = AnkiDeck(1, "Default"),
                error = DomainError.AnkiWriteFailed,
            ),
            modifier = Modifier.padding(16.dp),
        )
    }
}
