package com.dong.remna.core.designsystem.components

import androidx.compose.foundation.background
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
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaSpacing
import com.dong.remna.core.designsystem.theme.RemnaTheme

/**
 * One bar that shows how much of a limit is used: [used] of [limit].
 *
 * Built like the progress bar of the demo header: a `Box` in a `Box`, no Material component. The
 * text next to the bar says the same numbers, so TalkBack skips the bar.
 *
 * A [limit] of 0 or less draws an empty bar, and [used] above [limit] draws a full one.
 */
@Composable
fun RemnaUsageBar(used: Int, limit: Int, modifier: Modifier = Modifier) {
    val fraction = if (limit > 0) (used.toFloat() / limit).coerceIn(0f, 1f) else 0f
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(RemnaSpacing.Small)
            .clip(RemnaRadii.Pill)
            .background(RemnaColors.SurfaceTonal)
            .clearAndSetSemantics {},
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction)
                .fillMaxHeight()
                .clip(RemnaRadii.Pill)
                .background(RemnaColors.Primary),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFFFFF, widthDp = 360)
@Composable
private fun RemnaUsageBarPreview() {
    RemnaTheme {
        Column(modifier = Modifier.padding(RemnaSpacing.Medium)) {
            RemnaUsageBar(used = 0, limit = 3)
            RemnaUsageBar(used = 1, limit = 3, modifier = Modifier.padding(top = RemnaSpacing.Medium))
            RemnaUsageBar(used = 3, limit = 3, modifier = Modifier.padding(top = RemnaSpacing.Medium))
        }
    }
}
