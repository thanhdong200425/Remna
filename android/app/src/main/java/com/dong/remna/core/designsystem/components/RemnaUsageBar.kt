package com.dong.remna.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaSpacing
import com.dong.remna.core.designsystem.theme.RemnaTheme

/**
 * One bar that shows how much of a limit is left: [left] of [limit].
 *
 * - The fill is the part that is left. It goes from full to empty as scans are used, in the same
 *   direction as the text next to it ("2 of 3 scans left this week").
 * - The empty part is [RemnaColors.Outline], the color of every field border.
 * - With nothing left, the bar has the warning look of a field: [RemnaColors.WarningFill] inside a
 *   [RemnaColors.WarningRing] border.
 * - Why: until 2026-11-10 the fill was the used part on a [RemnaColors.SurfaceTonal] track. The
 *   track was about 1.2:1 against the white card, so a tester saw a full week as a white bar.
 *   The user chose this look on 2026-11-10 (option A of three rendered options).
 *
 * Built like the progress bar of the demo header: a `Box` in a `Box`, no Material component. The
 * text next to the bar says the same numbers, so TalkBack skips the bar.
 */
@Composable
fun RemnaUsageBar(left: Int, limit: Int, modifier: Modifier = Modifier) {
    val fraction = leftFraction(left = left, limit = limit)
    val bar = modifier
        .fillMaxWidth()
        .height(RemnaSpacing.Small)
        .clearAndSetSemantics {}
        .clip(RemnaRadii.Pill)

    if (fraction == 0f) {
        Box(
            bar
                .background(RemnaColors.WarningFill)
                .border(1.dp, RemnaColors.WarningRing, RemnaRadii.Pill),
        )
        return
    }

    Box(bar.background(RemnaColors.Outline)) {
        Box(
            Modifier
                .fillMaxWidth(fraction)
                .fillMaxHeight()
                .clip(RemnaRadii.Pill)
                .background(RemnaColors.Primary),
        )
    }
}

/**
 * The part of the bar to fill, from 0 to 1.
 *
 * - 0 when nothing is left, and when [limit] is 0 or less. The bar then has the warning look.
 * - Never above 1, also when [left] is above [limit].
 */
internal fun leftFraction(left: Int, limit: Int): Float =
    if (limit > 0) (left.toFloat() / limit).coerceIn(0f, 1f) else 0f

@Preview(showBackground = true, backgroundColor = 0xFFFFFFFF, widthDp = 360)
@Composable
private fun RemnaUsageBarPreview() {
    RemnaTheme {
        Column(modifier = Modifier.padding(RemnaSpacing.Medium)) {
            RemnaUsageBar(left = 3, limit = 3)
            RemnaUsageBar(left = 1, limit = 3, modifier = Modifier.padding(top = RemnaSpacing.Medium))
            RemnaUsageBar(left = 0, limit = 3, modifier = Modifier.padding(top = RemnaSpacing.Medium))
            RemnaUsageBar(left = 18, limit = 30, modifier = Modifier.padding(top = RemnaSpacing.Medium))
        }
    }
}
