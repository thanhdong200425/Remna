package com.dong.remna.core.designsystem.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dong.remna.R
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaControlHeight
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme

/** The "or" rule between Google and email on the welcome screen. */
@Composable
fun RemnaOrDivider(label: String, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(Modifier.weight(1f).height(1.dp).background(RemnaColors.Outline))
        Text(text = label, style = RemnaTextStyles.RowSubtitle, color = RemnaColors.Muted)
        Box(Modifier.weight(1f).height(1.dp).background(RemnaColors.Outline))
    }
}

/**
 * The address the user just entered, as a read-only field with a way back to the email field.
 *
 * It looks like a disabled [RemnaFormField]. The "Change" action sits inside the field at the end.
 * [label] is the uppercase caption above the field.
 */
@Composable
fun RemnaEmailField(
    label: String,
    email: String,
    changeLabel: String,
    onChange: () -> Unit,
    modifier: Modifier = Modifier,
) {
    RemnaFormField(
        label = label,
        value = email,
        onValueChange = {},
        enabled = false,
        modifier = modifier,
        trailing = {
            Text(
                text = changeLabel,
                style = RemnaTextStyles.TextButtonLabel,
                color = RemnaColors.PrimaryInk,
                // The padding is after `clickable`, so the touch area is 48dp tall, the height of
                // the field.
                modifier = Modifier
                    .clickable(role = Role.Button, onClick = onChange)
                    .padding(vertical = 14.dp),
            )
        },
    )
}

/**
 * Capsule with the Google "G" logo. [RemnaButton] is label-only, and Google needs the mark.
 *
 * White fill rather than the outlined button's transparent one: the mockup draws it as a card
 * sitting on the page background.
 */
@Composable
fun RemnaGoogleButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val inactive = !enabled || loading
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        modifier = modifier
            .height(RemnaControlHeight.Primary)
            .alpha(
                if (inactive) {
                    0.5f
                } else if (pressed) {
                    0.85f
                } else {
                    1f
                },
            )
            .clip(RemnaRadii.Pill)
            .background(RemnaColors.Card)
            .border(1.dp, RemnaColors.Outline, RemnaRadii.Pill)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = !inactive,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 22.dp),
    ) {
        // The logo keeps its own four colours, so it is an Image and is not tinted. It is
        // decorative: the label carries the meaning.
        Image(
            painter = painterResource(R.drawable.ic_google_g),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
        )
        Text(text = label, style = RemnaTextStyles.ButtonLabel, color = RemnaColors.Heading)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun RemnaAuthChromePreview() {
    RemnaTheme {
        androidx.compose.foundation.layout.Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            RemnaGoogleButton(label = "Continue with Google", onClick = {}, modifier = Modifier.fillMaxWidth())
            RemnaOrDivider(label = "or")
            RemnaEmailField(label = "Email", email = "an@example.com", changeLabel = "Change", onChange = {})
        }
    }
}
