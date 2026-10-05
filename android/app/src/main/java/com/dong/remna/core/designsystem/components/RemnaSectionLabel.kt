package com.dong.remna.core.designsystem.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import java.util.Locale

/**
 * The small uppercase label above a field or a block. Port of
 * `expo/src/components/ui/section-label.tsx`.
 *
 * The uppercasing is done here rather than asked of the caller, because the Expo component does it
 * in CSS (`textTransform: "uppercase"`) and the callers pass ordinary sentence-case words.
 * [Locale.ROOT] rather than the device locale: these are English UI labels, and Turkish's dotless
 * capital I would mangle them (`title` → `TİTLE`).
 */
@Composable
fun RemnaSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(Locale.ROOT),
        style = RemnaTextStyles.SectionLabel,
        color = RemnaColors.Muted,
        modifier = modifier,
    )
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun RemnaSectionLabelPreview() {
    RemnaTheme {
        RemnaSectionLabel(text = "Start time", modifier = Modifier.padding(16.dp))
    }
}
