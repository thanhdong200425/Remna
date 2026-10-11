package com.dong.remna.core.ui.anki

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dong.remna.R
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaButtonVariant
import com.dong.remna.core.designsystem.components.RemnaCard
import com.dong.remna.core.designsystem.components.RemnaTextButton
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaControlHeight
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.anki.AnkiAvailability
import com.dong.remna.core.domain.anki.AnkiDeck
import com.dong.remna.core.ui.domainErrorMessage

/**
 * "Also save to Anki", for the word review screen.
 *
 * Draws nothing when AnkiDroid cannot take a card, so the screen can always place it.
 */
@Composable
fun AnkiOption(viewModel: AnkiViewModel, modifier: Modifier = Modifier) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    AnkiSteps(viewModel = viewModel, uiState = uiState)

    AnkiOptionContent(
        uiState = uiState,
        onSwitchChange = viewModel::onSwitchChange,
        onDeckClick = viewModel::onDeckClick,
        onOpenSettings = { context.openAppSettings() },
        modifier = modifier,
    )
}

/**
 * What both Anki screens need around their content: the permission dialog, a fresh read of the
 * state on every resume, and the deck sheet.
 */
@Composable
internal fun AnkiSteps(viewModel: AnkiViewModel, uiState: AnkiUiState) {
    val requestPermission = rememberAnkiPermissionRequest(onResult = viewModel::onPermissionResult)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                AnkiEvent.RequestPermission -> requestPermission()
            }
        }
    }

    // After a trip to the system settings or to the store, the state can be another one.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResumed() }

    uiState.decks?.let { decks ->
        AnkiDeckSheet(
            decks = decks,
            selected = uiState.deck,
            onDeckPicked = viewModel::onDeckPicked,
            onDismiss = viewModel::onDeckSheetDismiss,
        )
    }
}

@Composable
internal fun AnkiOptionContent(
    uiState: AnkiUiState,
    onSwitchChange: (Boolean) -> Unit = {},
    onDeckClick: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (!uiState.optionVisible) return

    RemnaCard(padding = 18.dp, gap = 6.dp, modifier = modifier.fillMaxWidth()) {
        // The whole row is the switch, so the label is part of the touch target and a screen reader
        // reads the two as one control.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .toggleable(value = uiState.switchOn, role = Role.Switch, onValueChange = onSwitchChange),
        ) {
            Text(
                text = stringResource(R.string.anki_option_label),
                style = RemnaTextStyles.RowTitle,
                color = RemnaColors.Heading,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = uiState.switchOn,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = RemnaColors.Primary,
                    checkedThumbColor = RemnaColors.OnPrimary,
                    uncheckedTrackColor = RemnaColors.SurfaceTonal,
                    uncheckedThumbColor = RemnaColors.Muted,
                    uncheckedBorderColor = RemnaColors.Outline,
                ),
            )
        }

        uiState.deck?.let { deck -> AnkiDeckLine(deck = deck, onChangeClick = onDeckClick) }

        AnkiNotice(uiState = uiState, onOpenSettings = onOpenSettings)
    }
}

/** "Deck: Default" and "Change". The only place to change the deck: the app has no settings screen. */
@Composable
internal fun AnkiDeckLine(deck: AnkiDeck, onChangeClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            text = stringResource(R.string.anki_deck_line, deck.name),
            style = RemnaTextStyles.RowSubtitle,
            color = RemnaColors.Muted,
            modifier = Modifier.weight(1f),
        )
        RemnaTextButton(label = stringResource(R.string.anki_deck_change), onClick = onChangeClick)
    }
}

/**
 * Why Anki cannot take a card now, and the one thing the user can do about it. At most one text:
 * the state of AnkiDroid first, then the permission, then the last failure.
 */
@Composable
internal fun AnkiNotice(uiState: AnkiUiState, onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    val error = uiState.error
    val blocked = uiState.refusal == AnkiRefusal.Blocked
    val text = when {
        uiState.availability == AnkiAvailability.ApiOff -> stringResource(R.string.anki_api_off)

        blocked -> stringResource(R.string.anki_permission_blocked)

        uiState.refusal == AnkiRefusal.Refused -> stringResource(R.string.anki_permission_refused)

        // The shared texts for these three end with "tap Retry", and no Anki screen has a Retry
        // button. They can only come from the second half of a send: the card is in Anki by then,
        // and only the link to it is not saved.
        error == DomainError.Network || error == DomainError.Unreachable || error is DomainError.Unknown ->
            stringResource(R.string.anki_link_not_saved)

        error != null -> domainErrorMessage(error)

        else -> return
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier.fillMaxWidth()) {
        Text(text = text, style = RemnaTextStyles.Body, color = RemnaColors.Error)
        if (blocked) {
            RemnaButton(
                label = stringResource(R.string.anki_open_settings),
                onClick = onOpenSettings,
                variant = RemnaButtonVariant.Tonal,
                height = RemnaControlHeight.Secondary,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun AnkiOptionOnPreview() {
    RemnaTheme {
        AnkiOptionContent(
            uiState = AnkiUiState(
                availability = AnkiAvailability.Ready,
                saveToAnki = true,
                deck = AnkiDeck(1, "Default"),
            ),
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun AnkiOptionBlockedPreview() {
    RemnaTheme {
        AnkiOptionContent(
            uiState = AnkiUiState(availability = AnkiAvailability.PermissionNeeded, refusal = AnkiRefusal.Blocked),
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun AnkiOptionFailedPreview() {
    RemnaTheme {
        AnkiOptionContent(
            uiState = AnkiUiState(availability = AnkiAvailability.Ready, error = DomainError.AnkiWriteFailed),
            modifier = Modifier.padding(16.dp),
        )
    }
}
