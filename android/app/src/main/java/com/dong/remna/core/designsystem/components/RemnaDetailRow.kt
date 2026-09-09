package com.dong.remna.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme

/**
 * An icon-led row for a saved event: one fact per line, a divider between. Port of `IconRow` in
 * `expo/src/components/ui/detail-row.tsx`.
 *
 * Draws nothing when [primary] is null, exactly as the Expo component returns null — a saved event
 * with no location simply has no location row, rather than an empty one.
 *
 * The Expo version puts the hairline on the row itself (`borderBottomWidth`, suppressed on the
 * last); here it is a [HorizontalDivider] under the content for the same visual result, and [last]
 * still decides whether it is drawn, so callers port across unchanged.
 */
@Composable
fun RemnaIconRow(
    icon: RemnaIconName,
    primary: String?,
    modifier: Modifier = Modifier,
    secondary: String? = null,
    last: Boolean = false,
) {
    if (primary == null) return

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(vertical = 15.dp),
        ) {
            RemnaIcon(
                name = icon,
                size = 20.dp,
                tint = RemnaColors.Primary,
                modifier = Modifier.padding(top = 1.dp),
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(text = primary, style = RemnaTextStyles.DetailPrimary, color = RemnaColors.Heading)
                if (secondary != null) {
                    Text(text = secondary, style = RemnaTextStyles.DetailSecondary, color = RemnaColors.Muted)
                }
            }
        }
        if (!last) {
            HorizontalDivider(thickness = 1.dp, color = RemnaColors.Divider)
        }
    }
}

/**
 * A labelled block for a saved word, where the value is the thing being read. Port of
 * `LabeledBlock`.
 *
 * [size] and the italic option exist because a source sentence is set in italics at a different
 * size from a definition. Line height follows the Expo rule: the size plus eight.
 */
@Composable
fun RemnaLabeledBlock(
    label: String,
    value: String?,
    modifier: Modifier = Modifier,
    size: TextUnit = 16.sp,
    italic: Boolean = false,
) {
    if (value == null) return

    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = modifier) {
        RemnaSectionLabel(text = label)
        Text(
            text = value,
            style = RemnaTextStyles.DetailPrimary.copy(
                fontSize = size,
                lineHeight = (size.value + 8).sp,
                fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
            ),
            color = if (italic) RemnaColors.Body else RemnaColors.Heading,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFFFFF, widthDp = 360)
@Composable
private fun RemnaDetailRowPreview() {
    RemnaTheme {
        Column(modifier = Modifier.padding(16.dp)) {
            RemnaIconRow(
                icon = RemnaIconName.Clock,
                primary = "Friday, 6 September",
                secondary = "09:00 – 10:00 · Asia/Ho_Chi_Minh",
            )
            RemnaIconRow(icon = RemnaIconName.Pin, primary = "Meeting room 2")
            RemnaIconRow(icon = RemnaIconName.Notes, primary = "Bring the printed agenda.", last = true)
            RemnaLabeledBlock(
                label = "Source sentence",
                value = "Her skepticism was well earned.",
                italic = true,
            )
        }
    }
}
