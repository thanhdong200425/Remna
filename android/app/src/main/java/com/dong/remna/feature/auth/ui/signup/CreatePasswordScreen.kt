package com.dong.remna.feature.auth.ui.signup

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.dong.remna.feature.auth.ui.AuthBanner
import com.dong.remna.feature.auth.ui.AuthPasswordHint
import com.dong.remna.feature.auth.ui.AuthScaffold
import com.dong.remna.feature.auth.ui.AuthTitle
import com.dong.remna.feature.auth.ui.passwordFieldMessage

@Composable
fun CreatePasswordRoute(
    email: String,
    onBack: () -> Unit,
    onChangeEmail: () -> Unit,
    onCode: (Int) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CreatePasswordViewModel = hiltViewModel<CreatePasswordViewModel, CreatePasswordViewModel.Factory>(
        creationCallback = { it.create(email) },
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event -> onCode(event.resendAfterSeconds) }
    }
    CreatePasswordScreen(
        uiState = uiState,
        onBack = onBack,
        onChangeEmail = onChangeEmail,
        onPasswordChange = viewModel::onPasswordChange,
        onCreateAccount = viewModel::onCreateAccount,
        modifier = modifier,
    )
}

@Composable
internal fun CreatePasswordScreen(
    uiState: CreatePasswordUiState,
    onBack: () -> Unit,
    onChangeEmail: () -> Unit,
    onPasswordChange: (String) -> Unit,
    onCreateAccount: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fieldError = uiState.error?.passwordFieldMessage()
    AuthScaffold(modifier) {
        RemnaIconButton(icon = RemnaIconName.Back, label = stringResource(R.string.header_back), onClick = onBack)
        AuthTitle(stringResource(R.string.auth_create_title))
        RemnaEmailField(
            label = stringResource(R.string.auth_email_label),
            email = uiState.email,
            changeLabel = stringResource(R.string.auth_change),
            onChange = onChangeEmail,
            modifier = Modifier.fillMaxWidth(),
        )
        RemnaFormField(
            label = stringResource(R.string.auth_password_label),
            value = uiState.password,
            onValueChange = onPasswordChange,
            error = fieldError,
            secret = true,
            enabled = !uiState.busy,
            modifier = Modifier.fillMaxWidth(),
        )
        if (fieldError == null && uiState.error == null) {
            AuthPasswordHint(uiState.password)
        }
        if (fieldError == null) uiState.error?.let { AuthBanner(it) }
        RemnaButton(
            label = stringResource(R.string.auth_create_account),
            onClick = onCreateAccount,
            loading = uiState.busy,
            enabled = uiState.password.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
