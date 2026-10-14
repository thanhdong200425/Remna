package com.dong.remna.core.designsystem.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaControlHeight
import com.dong.remna.core.designsystem.theme.RemnaSpacing
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme

/**
 * A row that opens another screen: a label, an optional value at the end, and a chevron.
 *
 * Rows sit in one [RemnaCard] with `padding = 0.dp` and `gap = 0.dp`. The row has its own side
 * padding, so the tap area and the divider reach the edges of the card. [last] decides if the
 * divider under the row is drawn, like in [RemnaIconRow].
 *
 * The row grows with a larger system font: the height is a minimum, not a fixed value. A long
 * label goes to a second line, and the value keeps its place at the end.
 */
@Composable
fun RemnaNavRow(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    value: String? = null,
    last: Boolean = false,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RemnaSpacing.Small),
            modifier = Modifier
                .fillMaxWidth()
                // One node for TalkBack: "User settings, button", or "Subscription, Free, button".
                .clickable(role = Role.Button, onClick = onClick)
                .defaultMinSize(minHeight = RemnaControlHeight.Primary)
                .padding(horizontal = RemnaSpacing.Medium, vertical = RemnaSpacing.Small),
        ) {
            Text(
                text = label,
                style = RemnaTextStyles.DetailPrimary,
                color = RemnaColors.Heading,
                modifier = Modifier.weight(1f),
            )
            if (value != null) {
                Text(text = value, style = RemnaTextStyles.DetailSecondary, color = RemnaColors.Muted)
            }
            RemnaIcon(name = RemnaIconName.Chevron, size = ChevronSize, tint = RemnaColors.IconMuted)
        }
        if (!last) {
            HorizontalDivider(
                thickness = 1.dp,
                color = RemnaColors.Divider,
                modifier = Modifier.padding(horizontal = RemnaSpacing.Medium),
            )
        }
    }
}

/** The size of the icon in [RemnaIconRow]. */
private val ChevronSize = 20.dp

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun RemnaNavRowPreview() {
    RemnaTheme {
        RemnaCard(padding = 0.dp, gap = 0.dp, modifier = Modifier.padding(RemnaSpacing.Medium)) {
            RemnaNavRow(label = "User settings", onClick = {})
            RemnaNavRow(label = "Subscription", onClick = {}, value = "Free")
            RemnaNavRow(label = "Help & feedback", onClick = {}, last = true)
        }
    }
}
