package com.dong.remna.feature.auth.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dong.remna.R
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.designsystem.components.RemnaErrorToast
import com.dong.remna.core.designsystem.components.RemnaIcon
import com.dong.remna.core.designsystem.components.RemnaIconName
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.domain.auth.AuthErrorCodes
import com.dong.remna.core.domain.auth.AuthFields
import com.dong.remna.core.domain.auth.MIN_PASSWORD_LENGTH
import com.dong.remna.core.domain.auth.hasMinimumPasswordLength
import com.dong.remna.core.ui.WhiteStatusBarIcons
import com.dong.remna.core.ui.domainErrorMessage
import java.util.Locale

/**
 * The page every auth screen uses.
 *
 * [hero] is an optional picture above the content. It is as wide as the screen and starts at the
 * top edge, behind the status bar, and it scrolls with the page. A screen with no hero starts
 * below the status bar. The hero gets the largest height it may have, which is
 * [HERO_MAX_SCREEN_SHARE] of the screen. So the form under it stays on a short phone.
 *
 * [heroColor] is the background colour of the hero. It must be dark, because the status bar icons
 * are white while the hero is behind them. When the page scrolls, a strip of this colour covers
 * the status bar, so a light object in the hero never passes under the white icons.
 *
 * [toast] is an error that does not belong to one field, for example a failed Google sign-in. It
 * shows over the top of the page, below the status bar, and [onToastDismiss] is called when its
 * time is over.
 */
@Composable
internal fun AuthScaffold(
    modifier: Modifier = Modifier,
    hero: (@Composable (maxHeight: Dp) -> Unit)? = null,
    heroColor: Color = Color.Unspecified,
    toast: String? = null,
    onToastDismiss: () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val scroll = rememberScrollState()
    var heroHeight by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val statusBarHeight = WindowInsets.statusBars.getTop(density)
    // False again when the page scrolls the hero away from the status bar. This happens when the
    // keyboard opens on a short screen.
    val heroBehindStatusBar by remember(statusBarHeight) {
        derivedStateOf { scroll.value + statusBarHeight / 2 < heroHeight }
    }
    if (hero != null) WhiteStatusBarIcons(enabled = heroBehindStatusBar)

    BoxWithConstraints(modifier = modifier.fillMaxSize().background(RemnaColors.Background)) {
        val heroMaxHeight = maxHeight * HERO_MAX_SCREEN_SHARE
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .imePadding(),
        ) {
            if (hero != null) {
                Box(Modifier.onSizeChanged { heroHeight = it.height }) { hero(heroMaxHeight) }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .then(if (hero == null) Modifier.statusBarsPadding() else Modifier)
                    .padding(start = 20.dp, end = 20.dp, top = if (hero == null) 8.dp else 28.dp, bottom = 24.dp),
                content = content,
            )
        }
        if (hero != null && heroBehindStatusBar && statusBarHeight > 0) {
            // Clear when the page is at the top, and solid after one status bar height of scroll.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(with(density) { statusBarHeight.toDp() })
                    .graphicsLayer { alpha = (scroll.value / statusBarHeight.toFloat()).coerceAtMost(1f) }
                    .background(heroColor),
            )
        }
        RemnaErrorToast(
            message = toast,
            onDismiss = onToastDismiss,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        )
    }
}

// 0.36 changes nothing on a phone that is 800dp tall or more. There the hero is already shorter.
private const val HERO_MAX_SCREEN_SHARE = 0.36f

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

/**
 * A line about something that already happened, for example "Your account was deleted."
 *
 * It is a live region, so TalkBack reads it when the screen opens. The user has just left
 * another screen and does not know that this line is here.
 */
@Composable
internal fun AuthNotice(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(RemnaColors.SuccessSoft)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        RemnaIcon(name = RemnaIconName.Check, size = 18.dp, tint = RemnaColors.Success)
        Text(
            text = text,
            style = RemnaTextStyles.FieldNote,
            color = RemnaColors.Success,
            modifier = Modifier.weight(1f),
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
