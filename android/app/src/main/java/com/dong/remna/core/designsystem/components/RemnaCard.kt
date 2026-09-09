package com.dong.remna.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaShadows
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme

/**
 * The white surface everything sits on. Port of `expo/src/components/ui/card.tsx`.
 *
 * The defaults are the Expo component's arithmetic spelled out: `spacing.medium + 2` of padding
 * (18) and `spacing.medium` between children (16).
 */
@Composable
fun RemnaCard(
    modifier: Modifier = Modifier,
    padding: Dp = 18.dp,
    gap: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(gap),
        modifier = modifier
            .dropShadow(RemnaRadii.CardShape, RemnaShadows.Card)
            .clip(RemnaRadii.CardShape)
            .background(RemnaColors.Card)
            .padding(padding),
        content = content,
    )
}

@Preview(showBackground = true, backgroundColor = 0xFFE9ECF6, widthDp = 360)
@Composable
private fun RemnaCardPreview() {
    RemnaTheme {
        RemnaCard(modifier = Modifier.padding(16.dp).fillMaxWidth()) {
            Text("Team planning", style = RemnaTextStyles.RowTitle, color = RemnaColors.Heading)
            Text(
                "Tomorrow, 09:00 – 10:00",
                style = RemnaTextStyles.RowSubtitle,
                color = RemnaColors.Muted,
            )
        }
    }
}
