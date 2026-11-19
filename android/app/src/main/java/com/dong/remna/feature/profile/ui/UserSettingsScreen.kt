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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dong.remna.R
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaButtonVariant
import com.dong.remna.core.designsystem.components.RemnaCard
import com.dong.remna.core.designsystem.components.RemnaConfirmDialog
import com.dong.remna.core.designsystem.components.RemnaDeleteDialog
import com.dong.remna.core.designsystem.components.RemnaFormField
import com.dong.remna.core.designsystem.components.RemnaLabeledBlock
import com.dong.remna.core.designsystem.components.RemnaScreenHeader
import com.dong.remna.core.designsystem.components.RemnaTextButton
import com.dong.remna.core.designsystem.components.RemnaTextButtonTone
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaControlHeight
import com.dong.remna.core.designsystem.theme.RemnaSpacing
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.auth.AuthFields
import com.dong.remna.core.ui.fieldOrErrorMessage

/**
 * @param onBack the back arrow of the header.
 * @param onNameSaved the name was saved. The host shows a short message.
 */
@Composable
fun UserSettingsRoute(
    onBack: () -> Unit,
    onNameSaved: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: UserSettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                UserSettingsEvent.NameSaved -> onNameSaved()
            }
        }
    }

    UserSettingsScreen(
        uiState = uiState,
        onBack = onBack,
        onNameChange = viewModel::onNameChange,
        onSaveName = viewModel::saveName,
        onSignOut = viewModel::signOut,
        onDeleteAccount = viewModel::deleteAccount,
        modifier = modifier,
    )
}

/**
 * User settings: the name with its Save button, the email, the sign-in method, Sign out, and
 * Delete account at the end.
 *
 * It opens from the Profile tab and has a back arrow. The nav bar does not show here.
 *
 * Delete account is far from Sign out on purpose, so a tap that misses Sign out does not open
 * the delete dialog.
 *
 * Both actions ask first. See [SignOutDialog] and [DeleteAccountDialog].
 */
@Composable
internal fun UserSettingsScreen(
    uiState: UserSettingsUiState,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onNameChange: (String) -> Unit = {},
    onSaveName: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onDeleteAccount: () -> Unit = {},
) {
    var confirmingSignOut by remember { mutableStateOf(false) }
    var confirmingDelete by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize().background(RemnaColors.Background)) {
        RemnaScreenHeader(title = stringResource(R.string.profile_row_settings), onLeadingClick = onBack)

        Column(
            verticalArrangement = Arrangement.spacedBy(RemnaSpacing.Medium),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = RemnaSpacing.Medium)
                .padding(bottom = RemnaSpacing.Medium),
        ) {
            NameCard(uiState = uiState, onNameChange = onNameChange, onSaveName = onSaveName)

            RemnaCard(modifier = Modifier.fillMaxWidth()) {
                RemnaLabeledBlock(label = stringResource(R.string.settings_email_label), value = uiState.email)
                RemnaLabeledBlock(
                    label = stringResource(R.string.settings_sign_in_label),
                    value = stringResource(
                        when {
                            uiState.hasGoogle && uiState.hasPassword -> R.string.settings_sign_in_both

                            uiState.hasGoogle -> R.string.settings_sign_in_google

                            // Also an account with no password: it signs in with a code by email.
                            else -> R.string.settings_sign_in_email
                        },
                    ),
                )
            }

            RemnaButton(
                label = stringResource(R.string.profile_sign_out),
                onClick = { confirmingSignOut = true },
                variant = RemnaButtonVariant.Outlined,
                enabled = !uiState.deleting,
                modifier = Modifier.fillMaxWidth(),
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(RemnaSpacing.Small),
                modifier = Modifier.padding(top = RemnaSpacing.XLarge),
            ) {
                if (uiState.deleteFailed) {
                    // Not `domainErrorMessage`: its network sentences end with "tap Retry", and this
                    // screen has no Retry button.
                    Text(
                        text = stringResource(R.string.profile_delete_account_failed),
                        style = RemnaTextStyles.DetailSecondary,
                        color = RemnaColors.Error,
                    )
                }
                RemnaTextButton(
                    // The dialog closes on Confirm, so the label is the only sign that the request runs.
                    label = stringResource(
                        if (uiState.deleting) {
                            R.string.profile_deleting_account
                        } else {
                            R.string.profile_delete_account
                        },
                    ),
                    onClick = { confirmingDelete = true },
                    tone = RemnaTextButtonTone.Danger,
                    enabled = !uiState.deleting,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (confirmingSignOut) {
        SignOutDialog(
            onConfirm = {
                confirmingSignOut = false
                onSignOut()
            },
            onDismiss = { confirmingSignOut = false },
        )
    }

    if (confirmingDelete) {
        DeleteAccountDialog(
            onConfirm = {
                confirmingDelete = false
                onDeleteAccount()
            },
            onDismiss = { confirmingDelete = false },
        )
    }
}

/** The Name field and its Save button. An empty field removes the name. */
@Composable
private fun NameCard(uiState: UserSettingsUiState, onNameChange: (String) -> Unit, onSaveName: () -> Unit) {
    RemnaCard(modifier = Modifier.fillMaxWidth()) {
        RemnaFormField(
            label = stringResource(R.string.settings_name_label),
            value = uiState.name,
            onValueChange = onNameChange,
            placeholder = stringResource(R.string.settings_name_placeholder),
            error = when (val error = uiState.nameError) {
                NameError.TooLong -> stringResource(R.string.settings_name_too_long)
                is NameError.Refused -> error.api.fieldOrErrorMessage(AuthFields.DISPLAY_NAME)
                NameError.Failed -> stringResource(R.string.settings_name_failed)
                null -> null
            },
            enabled = !uiState.savingName && !uiState.deleting,
        )
        RemnaButton(
            label = stringResource(R.string.settings_name_save),
            onClick = onSaveName,
            variant = RemnaButtonVariant.Tonal,
            enabled = uiState.canSaveName,
            loading = uiState.savingName,
            height = RemnaControlHeight.Secondary,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * The confirmation before Sign out.
 *
 * - Why it asks: a tap by mistake ends the session on the server, so there is no undo. The user
 *   then signs in again with Google, a password or an email code.
 * - Sign out loses nothing: the saved items stay on the server. So the confirm button is not red.
 * - Added on 2026-11-10 after tester feedback. The user chose this short text (option A of three).
 */
@Composable
internal fun SignOutDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    RemnaConfirmDialog(
        title = stringResource(R.string.profile_sign_out_title),
        body = stringResource(R.string.profile_sign_out_body),
        confirmLabel = stringResource(R.string.profile_sign_out),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

/**
 * The confirmation before the account is deleted.
 *
 * It always asks. The server deletes the account, every saved item and every screenshot, and
 * nothing can bring them back. The auth contract also requires it: "the app confirms first".
 *
 * The body says that calendar events stay, because deleting one saved event does delete its
 * calendar event, and the user would expect the same here.
 */
@Composable
internal fun DeleteAccountDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    RemnaDeleteDialog(
        title = stringResource(R.string.profile_delete_account_title),
        body = stringResource(R.string.profile_delete_account_body),
        confirmLabel = stringResource(R.string.profile_delete_account_confirm),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun UserSettingsScreenPreview() {
    RemnaTheme {
        UserSettingsScreen(
            uiState = UserSettingsUiState(email = "an@example.com", hasGoogle = true, name = "An", savedName = "An"),
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun UserSettingsScreenFailuresPreview() {
    RemnaTheme {
        UserSettingsScreen(
            uiState = UserSettingsUiState(
                email = "an@example.com",
                hasPassword = true,
                name = "An",
                nameError = NameError.Failed,
                deleteFailed = true,
            ),
        )
    }
}

@Preview
@Composable
private fun SignOutDialogPreview() {
    RemnaTheme { SignOutDialog(onConfirm = {}, onDismiss = {}) }
}

@Preview
@Composable
private fun DeleteAccountDialogPreview() {
    RemnaTheme { DeleteAccountDialog(onConfirm = {}, onDismiss = {}) }
}
