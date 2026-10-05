package com.dong.remna.feature.auth.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.dong.remna.R
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.designsystem.components.RemnaIcon
import com.dong.remna.core.designsystem.components.RemnaIconName
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.domain.auth.AuthErrorCodes
import com.dong.remna.core.domain.auth.AuthFields
import com.dong.remna.core.domain.auth.MIN_PASSWORD_LENGTH
import com.dong.remna.core.domain.auth.hasMinimumPasswordLength
import com.dong.remna.core.ui.domainErrorMessage
import java.util.Locale

@Composable
internal fun AuthScaffold(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxSize()
            .background(RemnaColors.Background)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .imePadding()
            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
        content = content,
    )
}

@Composable
internal fun AuthTitle(text: String) {
    Text(text = text, style = RemnaTextStyles.HeroTitle, color = RemnaColors.Heading)
}

@Composable
internal fun AuthBody(text: String) {
    Text(text = text, style = RemnaTextStyles.ItemBody, color = RemnaColors.Body)
}

/** The code screen's sentence, with the address in the heading colour. */
@Composable
internal fun AuthCodeBody(template: String, email: String) {
    val start = template.indexOf(email)
    val annotated = buildAnnotatedString {
        if (start < 0) {
            append(template)
        } else {
            append(template.substring(0, start))
            withStyle(SpanStyle(color = RemnaColors.Heading, fontWeight = FontWeight.Bold)) {
                append(email)
            }
            append(template.substring(start + email.length))
        }
    }
    Text(text = annotated, style = RemnaTextStyles.ItemBody, color = RemnaColors.Body)
}

/**
 * The "Use at least 8 characters." line with a check icon in front.
 *
 * Muted while the password is too short, and green once it has [MIN_PASSWORD_LENGTH] characters.
 * It only shows the state. The server still checks the password.
 */
@Composable
internal fun AuthPasswordHint(password: String) {
    val color = if (hasMinimumPasswordLength(password)) RemnaColors.Success else RemnaColors.Muted
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        RemnaIcon(name = RemnaIconName.Check, size = 15.dp, tint = color)
        Text(
            text = stringResource(R.string.auth_password_hint),
            style = RemnaTextStyles.FieldNote,
            color = color,
        )
    }
}

@Composable
internal fun AuthBanner(error: DomainError) {
    Text(
        text = domainErrorMessage(error),
        style = RemnaTextStyles.FieldNote,
        color = RemnaColors.Error,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** `m:ss`, always two second digits. `Locale.US` so the colon cannot become another separator. */
internal fun resendClock(seconds: Int): String = "%d:%02d".format(Locale.US, seconds / 60, seconds % 60)

internal fun DomainError.emailFieldMessage(): String? = fieldMessage(AuthFields.EMAIL)

internal fun DomainError.passwordFieldMessage(): String? {
    val api = this as? DomainError.Api ?: return null
    if (api.code != AuthErrorCodes.WEAK_PASSWORD && api.code != AuthErrorCodes.INVALID_AUTH_REQUEST) return null
    return api.fieldErrors[AuthFields.PASSWORD] ?: api.fieldErrors[AuthFields.NEW_PASSWORD]
}

private fun DomainError.fieldMessage(field: String): String? {
    val api = this as? DomainError.Api ?: return null
    if (api.code != AuthErrorCodes.INVALID_AUTH_REQUEST && api.code != AuthErrorCodes.WEAK_PASSWORD) return null
    return api.fieldErrors[field]
}
