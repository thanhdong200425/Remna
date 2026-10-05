package com.dong.remna.feature.auth.ui.code

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dong.remna.R
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.designsystem.components.RemnaCodeInput
import com.dong.remna.core.designsystem.components.RemnaIconButton
import com.dong.remna.core.designsystem.components.RemnaIconName
import com.dong.remna.core.designsystem.components.RemnaTextButton
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.domain.auth.AuthErrorCodes
import com.dong.remna.core.domain.auth.CodePurpose
import com.dong.remna.core.ui.domainErrorMessage
import com.dong.remna.feature.auth.ui.AuthCodeBody
import com.dong.remna.feature.auth.ui.AuthScaffold
import com.dong.remna.feature.auth.ui.AuthTitle
import com.dong.remna.feature.auth.ui.resendClock

@Composable
fun EnterCodeRoute(
    email: String,
    purpose: CodePurpose,
    resendAfterSeconds: Int,
    onBack: () -> Unit,
    onDifferentEmail: () -> Unit,
    onNewPassword: (String) -> Unit,
    onSignedIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EnterCodeViewModel = hiltViewModel<EnterCodeViewModel, EnterCodeViewModel.Factory>(
        creationCallback = { it.create(email, purpose, resendAfterSeconds) },
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                EnterCodeEvent.SignedIn -> onSignedIn()
                is EnterCodeEvent.NewPassword -> onNewPassword(event.code)
            }
        }
    }
    EnterCodeScreen(
        uiState = uiState,
        onBack = onBack,
        onDifferentEmail = onDifferentEmail,
        onCodeChange = viewModel::onCodeChange,
        onResend = viewModel::onResend,
        modifier = modifier,
    )
}

@Composable
internal fun EnterCodeScreen(
    uiState: EnterCodeUiState,
    onBack: () -> Unit,
    onDifferentEmail: () -> Unit,
    onCodeChange: (String) -> Unit,
    onResend: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = when (uiState.purpose) {
        CodePurpose.Signup -> stringResource(R.string.auth_verify_title)
        CodePurpose.Login -> stringResource(R.string.auth_check_title)
        CodePurpose.PasswordReset -> stringResource(R.string.auth_reset_title)
    }
    val codeError = (uiState.error as? DomainError.Api)?.code == AuthErrorCodes.INVALID_CODE
    AuthScaffold(modifier) {
        RemnaIconButton(icon = RemnaIconName.Back, label = stringResource(R.string.header_back), onClick = onBack)
        AuthTitle(title)
        AuthCodeBody(stringResource(R.string.auth_code_body, uiState.email), uiState.email)
        RemnaCodeInput(
            value = uiState.code,
            onValueChange = onCodeChange,
            label = stringResource(R.string.auth_code_label),
            error = codeError,
        )
        uiState.error?.let { error ->
            Text(
                text = domainErrorMessage(error),
                style = RemnaTextStyles.FieldNote,
                color = RemnaColors.Error,
            )
        }
        if (uiState.secondsRemaining > 0) {
            Text(
                text = stringResource(R.string.auth_resend_countdown, resendClock(uiState.secondsRemaining)),
                style = RemnaTextStyles.RowSubtitle,
                color = RemnaColors.Muted,
            )
        } else {
            RemnaTextButton(
                label = stringResource(R.string.auth_resend),
                onClick = onResend,
                enabled = !uiState.busy,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        RemnaTextButton(
            label = stringResource(R.string.auth_different_email),
            onClick = onDifferentEmail,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
