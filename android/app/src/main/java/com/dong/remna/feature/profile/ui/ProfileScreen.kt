package com.dong.remna.feature.profile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dong.remna.R
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaButtonVariant
import com.dong.remna.core.designsystem.components.RemnaCard
import com.dong.remna.core.designsystem.components.RemnaFloatingNavBar
import com.dong.remna.core.designsystem.components.RemnaNavBarClearance
import com.dong.remna.core.designsystem.components.RemnaNavTab
import com.dong.remna.core.designsystem.components.RemnaTextButton
import com.dong.remna.core.designsystem.components.RemnaTextButtonTone
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme

@Composable
fun ProfileRoute(
    onHomeClick: () -> Unit,
    onLibraryClick: () -> Unit,
    onChooseScreenshotClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    ProfileScreen(
        uiState = uiState,
        onHomeClick = onHomeClick,
        onLibraryClick = onLibraryClick,
        onChooseScreenshotClick = onChooseScreenshotClick,
        onSignOut = viewModel::signOut,
        onDeleteAccount = viewModel::deleteAccount,
        modifier = modifier,
    )
}

/**
 * The Profile tab: the email and Sign out at the top, and Delete account alone above the nav bar.
 *
 * It is a tab like Home and Library, so it has the nav bar and no back arrow.
 *
 * Delete account is far from Sign out on purpose, so a tap that misses Sign out does not open
 * the delete dialog.
 */
@Composable
internal fun ProfileScreen(
    uiState: ProfileUiState,
    modifier: Modifier = Modifier,
    onHomeClick: () -> Unit = {},
    onLibraryClick: () -> Unit = {},
    onChooseScreenshotClick: () -> Unit = {},
    onSignOut: () -> Unit = {},
    onDeleteAccount: () -> Unit = {},
) {
    var confirming by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize().background(RemnaColors.Background)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                // Delete account does not scroll, so it must end above the nav bar. The bar is
                // RemnaNavBarClearance tall, measured from the top of the system navigation bar.
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = RemnaNavBarClearance),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = stringResource(R.string.profile_title),
                    style = RemnaTextStyles.AppTitle,
                    color = RemnaColors.Heading,
                    modifier = Modifier.height(52.dp),
                )
                RemnaCard(modifier = Modifier.fillMaxWidth()) {
                    Text(text = uiState.email, style = RemnaTextStyles.DetailPrimary, color = RemnaColors.Heading)
                }
                RemnaButton(
                    label = stringResource(R.string.profile_sign_out),
                    onClick = onSignOut,
                    variant = RemnaButtonVariant.Outlined,
                    enabled = !uiState.deleting,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(top = 12.dp),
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
                    onClick = { confirming = true },
                    tone = RemnaTextButtonTone.Danger,
                    enabled = !uiState.deleting,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        RemnaFloatingNavBar(
            active = RemnaNavTab.Profile,
            onHomeClick = onHomeClick,
            onLibraryClick = onLibraryClick,
            // Profile is already the destination showing, so its own tab does nothing.
            onProfileClick = {},
            onScanClick = onChooseScreenshotClick,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    if (confirming) {
        DeleteAccountDialog(
            onConfirm = {
                confirming = false
                onDeleteAccount()
            },
            onDismiss = { confirming = false },
        )
    }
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.profile_delete_account_title),
                style = RemnaTextStyles.EmptyTitle,
                color = RemnaColors.Heading,
            )
        },
        text = {
            Text(
                text = stringResource(R.string.profile_delete_account_body),
                style = RemnaTextStyles.Body,
                color = RemnaColors.Body,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = stringResource(R.string.profile_delete_account_confirm),
                    style = RemnaTextStyles.TextButtonLabel,
                    color = RemnaColors.Error,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.profile_delete_account_cancel),
                    style = RemnaTextStyles.TextButtonLabel,
                    color = RemnaColors.Primary,
                )
            }
        },
        containerColor = RemnaColors.Card,
        shape = RemnaRadii.CardShape,
    )
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun ProfileScreenPreview() {
    RemnaTheme { ProfileScreen(uiState = ProfileUiState(email = "an@example.com")) }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun ProfileScreenDeleteFailedPreview() {
    RemnaTheme {
        ProfileScreen(uiState = ProfileUiState(email = "an@example.com", deleteFailed = true))
    }
}

@Preview
@Composable
private fun DeleteAccountDialogPreview() {
    RemnaTheme { DeleteAccountDialog(onConfirm = {}, onDismiss = {}) }
}
