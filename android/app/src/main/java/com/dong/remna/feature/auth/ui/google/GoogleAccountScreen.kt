package com.dong.remna.feature.auth.ui.google

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dong.remna.R
import com.dong.remna.core.designsystem.components.RemnaEmailField
import com.dong.remna.core.designsystem.components.RemnaGoogleButton
import com.dong.remna.core.designsystem.components.RemnaIconButton
import com.dong.remna.core.designsystem.components.RemnaIconName
import com.dong.remna.core.designsystem.components.RemnaTextButton
import com.dong.remna.core.ui.domainErrorMessage
import com.dong.remna.feature.auth.ui.AuthBanner
import com.dong.remna.feature.auth.ui.AuthBody
import com.dong.remna.feature.auth.ui.AuthScaffold
import com.dong.remna.feature.auth.ui.AuthTitle

@Composable
fun GoogleAccountRoute(
    email: String,
    onBack: () -> Unit,
    onChangeEmail: () -> Unit,
    onCode: (Int) -> Unit,
    onSignedIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GoogleAccountViewModel = hiltViewModel<GoogleAccountViewModel, GoogleAccountViewModel.Factory>(
        creationCallback = { it.create(email) },
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is GoogleAccountEvent.Code -> onCode(event.resendAfterSeconds)
                GoogleAccountEvent.SignedIn -> onSignedIn()
            }
        }
    }
    GoogleAccountScreen(
        uiState = uiState,
        onBack = onBack,
        onChangeEmail = onChangeEmail,
        onGoogle = viewModel::onGoogle,
        onEmailCode = viewModel::onEmailCode,
        onGoogleErrorShown = viewModel::onGoogleErrorShown,
        modifier = modifier,
    )
}

@Composable
internal fun GoogleAccountScreen(
    uiState: GoogleAccountUiState,
    onBack: () -> Unit,
    onChangeEmail: () -> Unit,
    onGoogle: () -> Unit,
    onEmailCode: () -> Unit,
    modifier: Modifier = Modifier,
    onGoogleErrorShown: () -> Unit = {},
) {
    AuthScaffold(
        modifier = modifier,
        toast = uiState.googleError?.let { domainErrorMessage(it) },
        onToastDismiss = onGoogleErrorShown,
    ) {
        RemnaIconButton(icon = RemnaIconName.Back, label = stringResource(R.string.header_back), onClick = onBack)
        AuthTitle(stringResource(R.string.auth_google_title))
        RemnaEmailField(
            label = stringResource(R.string.auth_email_label),
            email = uiState.email,
            changeLabel = stringResource(R.string.auth_change),
            onChange = onChangeEmail,
            modifier = Modifier.fillMaxWidth(),
        )
        AuthBody(stringResource(R.string.auth_google_body))
        uiState.error?.let { AuthBanner(it) }
        RemnaGoogleButton(
            label = stringResource(R.string.auth_continue_google),
            onClick = onGoogle,
            enabled = !uiState.busy,
            loading = uiState.busy,
            modifier = Modifier.fillMaxWidth(),
        )
        RemnaTextButton(
            label = stringResource(R.string.auth_email_code),
            onClick = onEmailCode,
            enabled = !uiState.busy,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
