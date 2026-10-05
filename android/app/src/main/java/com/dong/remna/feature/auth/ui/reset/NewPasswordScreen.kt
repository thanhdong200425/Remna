package com.dong.remna.feature.auth.ui.reset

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
fun NewPasswordRoute(
    email: String,
    code: String,
    onBack: () -> Unit,
    onChangeEmail: () -> Unit,
    onSignedIn: () -> Unit,
    onInvalidCode: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NewPasswordViewModel = hiltViewModel<NewPasswordViewModel, NewPasswordViewModel.Factory>(
        creationCallback = { it.create(email, code) },
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                NewPasswordEvent.SignedIn -> onSignedIn()
                NewPasswordEvent.InvalidCode -> onInvalidCode()
            }
        }
    }
    NewPasswordScreen(
        uiState = uiState,
        onBack = onBack,
        onChangeEmail = onChangeEmail,
        onPasswordChange = viewModel::onPasswordChange,
        onSave = viewModel::onSave,
        modifier = modifier,
    )
}

@Composable
internal fun NewPasswordScreen(
    uiState: NewPasswordUiState,
    onBack: () -> Unit,
    onChangeEmail: () -> Unit,
    onPasswordChange: (String) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fieldError = uiState.error?.passwordFieldMessage()
    AuthScaffold(modifier) {
        RemnaIconButton(icon = RemnaIconName.Back, label = stringResource(R.string.header_back), onClick = onBack)
        AuthTitle(stringResource(R.string.auth_new_password_title))
        RemnaEmailField(
            label = stringResource(R.string.auth_email_label),
            email = uiState.email,
            changeLabel = stringResource(R.string.auth_change),
            onChange = onChangeEmail,
            modifier = Modifier.fillMaxWidth(),
        )
        RemnaFormField(
            label = stringResource(R.string.auth_new_password_label),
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
            label = stringResource(R.string.auth_save_sign_in),
            onClick = onSave,
            loading = uiState.busy,
            enabled = uiState.password.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
