package com.dong.remna.feature.auth.ui.password

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dong.remna.R
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaEmailField
import com.dong.remna.core.designsystem.components.RemnaFormField
import com.dong.remna.core.designsystem.components.RemnaIconButton
import com.dong.remna.core.designsystem.components.RemnaIconName
import com.dong.remna.core.designsystem.components.RemnaTextButton
import com.dong.remna.core.domain.auth.CodePurpose
import com.dong.remna.feature.auth.ui.AuthBanner
import com.dong.remna.feature.auth.ui.AuthScaffold
import com.dong.remna.feature.auth.ui.AuthTitle
import com.dong.remna.feature.auth.ui.passwordFieldMessage

@Composable
fun EnterPasswordRoute(
    email: String,
    onBack: () -> Unit,
    onChangeEmail: () -> Unit,
    onCode: (CodePurpose, Int) -> Unit,
    onSignedIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EnterPasswordViewModel = hiltViewModel<EnterPasswordViewModel, EnterPasswordViewModel.Factory>(
        creationCallback = { it.create(email) },
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is EnterPasswordEvent.Code -> onCode(event.purpose, event.resendAfterSeconds)
                EnterPasswordEvent.SignedIn -> onSignedIn()
            }
        }
    }
    EnterPasswordScreen(
        uiState = uiState,
        onBack = onBack,
        onChangeEmail = onChangeEmail,
        onPasswordChange = viewModel::onPasswordChange,
        onSignIn = viewModel::onSignIn,
        onEmailCode = viewModel::onEmailCode,
        onForgotPassword = viewModel::onForgotPassword,
        modifier = modifier,
    )
}

@Composable
internal fun EnterPasswordScreen(
    uiState: EnterPasswordUiState,
    onBack: () -> Unit,
    onChangeEmail: () -> Unit,
    onPasswordChange: (String) -> Unit,
    onSignIn: () -> Unit,
    onEmailCode: () -> Unit,
    onForgotPassword: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fieldError = uiState.error?.passwordFieldMessage()
    AuthScaffold(modifier) {
        RemnaIconButton(icon = RemnaIconName.Back, label = stringResource(R.string.header_back), onClick = onBack)
        AuthTitle(stringResource(R.string.auth_password_title))
        RemnaEmailField(
            label = stringResource(R.string.auth_email_label),
            email = uiState.email,
            changeLabel = stringResource(R.string.auth_change),
            onChange = onChangeEmail,
            modifier = Modifier.fillMaxWidth(),
        )
        // The field and "Forgot password?" sit together, so the link has no 16dp gap above it.
        Column(modifier = Modifier.fillMaxWidth()) {
            RemnaFormField(
                label = stringResource(R.string.auth_password_label),
                value = uiState.password,
                onValueChange = onPasswordChange,
                error = fieldError,
                secret = true,
                enabled = !uiState.busy,
                modifier = Modifier.fillMaxWidth(),
            )
            RemnaTextButton(
                label = stringResource(R.string.auth_forgot),
                onClick = onForgotPassword,
                enabled = !uiState.busy,
                modifier = Modifier.align(Alignment.End),
            )
        }
        if (fieldError == null) uiState.error?.let { AuthBanner(it) }
        RemnaButton(
            label = stringResource(R.string.auth_sign_in_action),
            onClick = onSignIn,
            loading = uiState.busy,
            enabled = uiState.password.isNotEmpty(),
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
