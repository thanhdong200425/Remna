package com.dong.remna.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaShadows
import com.dong.remna.core.designsystem.theme.RemnaTheme

/**
 * The circular white chip used for back and screen actions in the top bar. Port of
 * `expo/src/components/ui/icon-button.tsx`.
 *
 * 44dp, which is already an acceptable touch target, so unlike Monee's header buttons there is no
 * `requiredSize` trick here — the design's own measurement is large enough.
 *
 * [label] is required, not optional: the glyph inside is decorative and announces nothing, so this
 * is the only thing a screen reader has to go on.
 */
@Composable
fun RemnaIconButton(
    icon: RemnaIconName,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = RemnaColors.Heading,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(44.dp)
            .alpha(if (pressed) PRESSED_ALPHA else 1f)
            .dropShadow(RemnaRadii.Pill, RemnaShadows.Chip)
            .clip(RemnaRadii.Pill)
            .background(RemnaColors.Card)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = label },
    ) {
        RemnaIcon(name = icon, size = 22.dp, tint = tint)
    }
}

private const val PRESSED_ALPHA = 0.7f

@Preview(showBackground = true, backgroundColor = 0xFFE9ECF6, widthDp = 360)
@Composable
private fun RemnaIconButtonPreview() {
    RemnaTheme {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            RemnaIconButton(icon = RemnaIconName.Back, label = "Go back", onClick = {})
            RemnaIconButton(icon = RemnaIconName.Search, label = "Search saved items", onClick = {})
            RemnaIconButton(
                icon = RemnaIconName.Trash,
                label = "Delete",
                onClick = {},
                tint = RemnaColors.Error,
            )
        }
    }
}
