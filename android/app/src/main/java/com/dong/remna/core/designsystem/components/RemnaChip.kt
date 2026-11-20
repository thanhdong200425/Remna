package com.dong.remna.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaControlHeight
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme

/** Which palette a chip is tinted from. Port of `chip.tsx`'s `tone`. */
enum class RemnaChipTone {
    Primary,
    Word,
}

/**
 * A selectable pill: library filters, reminder presets, part of speech. Port of
 * `expo/src/components/ui/chip.tsx`.
 *
 * The role is `radio`, as in the Expo component — these appear in groups where exactly one is
 * chosen, and that is what a screen reader needs to hear.
 */
@Composable
fun RemnaChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: RemnaChipTone = RemnaChipTone.Primary,
    enabled: Boolean = true,
    horizontalPadding: Dp = 18.dp,
) {
    val fill = if (tone == RemnaChipTone.Word) RemnaColors.SuccessSoft else RemnaColors.PrimarySoft
    val ink = if (tone == RemnaChipTone.Word) RemnaColors.Success else RemnaColors.OnPrimarySoft
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(RemnaControlHeight.Chip)
            .alpha(if (pressed) PRESSED_ALPHA else 1f)
            .clip(RemnaRadii.Pill)
            .background(if (selected) fill else Color.Transparent)
            .border(1.dp, if (selected) fill else RemnaColors.Outline, RemnaRadii.Pill)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics { this.selected = selected }
            .padding(horizontal = horizontalPadding),
    ) {
        Text(
            text = label,
            style = RemnaTextStyles.ChipLabel,
            color = if (selected) ink else RemnaColors.Body,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private const val PRESSED_ALPHA = 0.75f

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun RemnaChipPreview() {
    RemnaTheme {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            RemnaChip(label = "All", selected = true, onClick = {})
            RemnaChip(label = "Events", selected = false, onClick = {})
            RemnaChip(label = "noun", selected = true, onClick = {}, tone = RemnaChipTone.Word)
        }
    }
}
