package com.dong.remna.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dong.remna.R
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaControlHeight
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaShadows
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme

/** Port of `ButtonVariant` in `expo/src/components/ui/button.tsx`. */
enum class RemnaButtonVariant {
    Filled,
    Tonal,
    Outlined,
    Danger,

    /**
     * Lime with an ink label, for a screen with a cobalt background: the paywall. The Harbor Blue
     * fill of [Filled] is hard to see on cobalt. Not in the Expo set.
     */
    Brand,
}

private data class ButtonTone(val background: Color, val border: Color?, val label: Color)

@Composable
private fun toneOf(variant: RemnaButtonVariant): ButtonTone = when (variant) {
    RemnaButtonVariant.Filled -> ButtonTone(RemnaColors.Primary, null, RemnaColors.OnPrimary)

    RemnaButtonVariant.Tonal -> ButtonTone(RemnaColors.PrimarySoft, null, RemnaColors.OnPrimarySoft)

    RemnaButtonVariant.Outlined -> ButtonTone(Color.Transparent, RemnaColors.Outline, RemnaColors.Body)

    RemnaButtonVariant.Danger -> ButtonTone(Color.Transparent, RemnaColors.Outline, RemnaColors.Error)

    RemnaButtonVariant.Brand ->
        ButtonTone(colorResource(R.color.brand_lime), null, colorResource(R.color.brand_ink))
}

/**
 * A full-round capsule. Label only — icons live in the header and in rows.
 *
 * Built on `Box` + `clickable` rather than Material's `Button`, because Material's would bring its
 * own container colours, ripple, minimum size and content padding, and the design specifies all
 * four. The three states are the Expo component's: 0.5 alpha when disabled or loading, 0.85 while
 * pressed, 1 otherwise.
 *
 * @param loading swaps the label for a spinner. Separate from [enabled] because a request in flight
 *   should still read as the primary action, not as a dead control.
 */
@Composable
fun RemnaButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: RemnaButtonVariant = RemnaButtonVariant.Filled,
    enabled: Boolean = true,
    loading: Boolean = false,
    height: Dp = RemnaControlHeight.Primary,
) {
    val tone = toneOf(variant)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val inactive = !enabled || loading

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(height)
            .alpha(
                if (inactive) {
                    DISABLED_ALPHA
                } else if (pressed) {
                    PRESSED_ALPHA
                } else {
                    1f
                },
            )
            .then(
                // A soft shadow under the filled button only, and only while it can be pressed.
                if (variant == RemnaButtonVariant.Filled && !inactive) {
                    Modifier.dropShadow(RemnaRadii.Pill, RemnaShadows.Button)
                } else {
                    Modifier
                },
            )
            .clip(RemnaRadii.Pill)
            .background(tone.background)
            .then(
                tone.border?.let { Modifier.border(1.dp, it, RemnaRadii.Pill) } ?: Modifier,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = !inactive,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 22.dp),
    ) {
        if (loading) {
            CircularProgressIndicator(
                color = tone.label,
                strokeWidth = 2.dp,
                modifier = Modifier.size(20.dp),
            )
        } else {
            Text(
                text = label,
                style = RemnaTextStyles.ButtonLabel,
                color = tone.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * A low-emphasis action that reads as a link rather than a control. Port of `TextButton`.
 *
 * 44dp tall with no background, which is the design's own minimum touch target.
 */
@Composable
fun RemnaTextButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: RemnaTextButtonTone = RemnaTextButtonTone.Primary,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val color = when (tone) {
        RemnaTextButtonTone.Primary -> RemnaColors.PrimaryInk
        RemnaTextButtonTone.Danger -> RemnaColors.Error
        RemnaTextButtonTone.Muted -> RemnaColors.Body
        RemnaTextButtonTone.OnDark -> Color.White
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(44.dp)
            .alpha(
                if (!enabled) {
                    DISABLED_ALPHA
                } else if (pressed) {
                    TEXT_PRESSED_ALPHA
                } else {
                    1f
                },
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        Text(text = label, style = RemnaTextStyles.TextButtonLabel, color = color)
    }
}

enum class RemnaTextButtonTone {
    Primary,
    Danger,
    Muted,

    /** White, for a dark or cobalt background: the paywall. */
    OnDark,
}

/**
 * Abandon on the left, proceed on the right, in one row. Port of `ActionRow`.
 *
 * The Expo version gives each child `flex: 1`; here the caller applies `Modifier.weight(1f)`, which
 * is the Compose equivalent and is why this is a [RowScope] lambda.
 */
@Composable
fun RemnaActionRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

private const val DISABLED_ALPHA = 0.5f
private const val PRESSED_ALPHA = 0.85f
private const val TEXT_PRESSED_ALPHA = 0.7f

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun RemnaButtonPreview() {
    RemnaTheme {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            RemnaButton(label = "Choose screenshot", onClick = {}, modifier = Modifier.fillMaxWidth())
            RemnaButton(
                label = "Resume draft",
                onClick = {},
                variant = RemnaButtonVariant.Outlined,
                height = RemnaControlHeight.Secondary,
                modifier = Modifier.fillMaxWidth(),
            )
            RemnaButton(label = "Analyzing", onClick = {}, loading = true, modifier = Modifier.fillMaxWidth())
            RemnaActionRow {
                RemnaButton(
                    label = "Discard",
                    onClick = {},
                    variant = RemnaButtonVariant.Danger,
                    modifier = Modifier.weight(1f),
                )
                RemnaButton(
                    label = "Save",
                    onClick = {},
                    variant = RemnaButtonVariant.Tonal,
                    modifier = Modifier.weight(1f),
                )
            }
            RemnaTextButton(label = "Not now", onClick = {}, tone = RemnaTextButtonTone.Muted)
        }
    }
}
