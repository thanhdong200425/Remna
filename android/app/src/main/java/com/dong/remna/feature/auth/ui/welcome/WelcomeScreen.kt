package com.dong.remna.feature.auth.ui.welcome

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dong.remna.R
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaFormField
import com.dong.remna.core.designsystem.components.RemnaGoogleButton
import com.dong.remna.core.designsystem.components.RemnaOrDivider
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.ui.domainErrorMessage
import com.dong.remna.feature.auth.ui.AuthBanner
import com.dong.remna.feature.auth.ui.AuthBody
import com.dong.remna.feature.auth.ui.AuthNotice
import com.dong.remna.feature.auth.ui.AuthScaffold
import com.dong.remna.feature.auth.ui.AuthTitle
import com.dong.remna.feature.auth.ui.emailFieldMessage

@Composable
fun WelcomeRoute(
    onPassword: (String) -> Unit,
    onGoogleAccount: (String) -> Unit,
    onSignUp: (String) -> Unit,
    onSignedIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WelcomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is WelcomeEvent.Password -> onPassword(event.email)
                is WelcomeEvent.Google -> onGoogleAccount(event.email)
                is WelcomeEvent.SignUp -> onSignUp(event.email)
                WelcomeEvent.SignedIn -> onSignedIn()
            }
        }
    }
    WelcomeScreen(
        uiState = uiState,
        onEmailChange = viewModel::onEmailChange,
        onContinue = viewModel::onContinue,
        onGoogle = viewModel::onGoogle,
        onGoogleErrorShown = viewModel::onGoogleErrorShown,
        modifier = modifier,
    )
}

@Composable
internal fun WelcomeScreen(
    uiState: WelcomeUiState,
    onEmailChange: (String) -> Unit,
    onContinue: () -> Unit,
    onGoogle: () -> Unit,
    modifier: Modifier = Modifier,
    onGoogleErrorShown: () -> Unit = {},
) {
    val missing = if (uiState.emailMissing) stringResource(R.string.auth_email_required) else null
    val fieldError = uiState.error?.emailFieldMessage()
    val fieldText = missing ?: fieldError
    AuthScaffold(
        modifier = modifier,
        hero = { maxHeight -> WelcomeArt(heightLimit = maxHeight) },
        heroColor = colorResource(R.color.brand_cobalt),
        toast = uiState.googleError?.let { domainErrorMessage(it) },
        onToastDismiss = onGoogleErrorShown,
    ) {
        if (uiState.accountDeleted) AuthNotice(stringResource(R.string.auth_account_deleted))
        AuthTitle(stringResource(R.string.auth_welcome_title))
        AuthBody(stringResource(R.string.auth_welcome_body))
        Spacer(Modifier.height(8.dp))
        RemnaGoogleButton(
            label = stringResource(R.string.auth_continue_google),
            onClick = onGoogle,
            enabled = !uiState.busy,
            modifier = Modifier.fillMaxWidth(),
        )
        RemnaOrDivider(stringResource(R.string.auth_or))
        RemnaFormField(
            label = stringResource(R.string.auth_email_label),
            value = uiState.email,
            onValueChange = onEmailChange,
            error = fieldText,
            enabled = !uiState.busy,
            keyboardType = KeyboardType.Email,
            modifier = Modifier.fillMaxWidth(),
        )
        if (fieldText == null) {
            uiState.error?.let { AuthBanner(it) }
        }
        RemnaButton(
            label = stringResource(R.string.auth_continue),
            onClick = onContinue,
            loading = uiState.busy,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun WelcomeScreenAccountDeletedPreview() {
    RemnaTheme {
        WelcomeScreen(
            uiState = WelcomeUiState(accountDeleted = true),
            onEmailChange = {},
            onContinue = {},
            onGoogle = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun WelcomeScreenPreview() {
    RemnaTheme {
        WelcomeScreen(
            uiState = WelcomeUiState(email = "an@example.com"),
            onEmailChange = {},
            onContinue = {},
            onGoogle = {},
        )
    }
}
