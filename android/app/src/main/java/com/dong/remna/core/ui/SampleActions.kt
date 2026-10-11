package com.dong.remna.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dong.remna.R
import com.dong.remna.core.designsystem.components.RemnaActionRow
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaButtonVariant
import com.dong.remna.core.designsystem.theme.RemnaControlHeight
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme

/**
 * The demo's two choices: Discard and Save to library.
 *
 * They are side by side, like the two buttons of a real draft, when both labels fit. When a label
 * does not fit, they are stacked with Save on top, so each one gets the full width. That happens on
 * a 320dp phone at the large font size, where "Save to library" needs more room than its side of
 * the row has.
 *
 * The check measures the labels, not the buttons. A button that shows its spinner is narrower, and
 * the layout must not change while a save runs.
 *
 * @param saveLabel "Save to library", or "Retry saving" when a calendar sample already has its event.
 */
@Composable
fun SampleActions(
    saveLabel: String,
    onSave: () -> Unit,
    onDiscard: () -> Unit,
    saving: Boolean,
    modifier: Modifier = Modifier,
    saveEnabled: Boolean = true,
) {
    val discardLabel = stringResource(R.string.draft_discard)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val sideBySide = remember(saveLabel, discardLabel, maxWidth, density) {
            fun buttonWidth(label: String): Dp {
                val text = measurer.measure(text = label, style = RemnaTextStyles.ButtonLabel, maxLines = 1)
                return with(density) { text.size.width.toDp() } + ButtonSidePadding * 2
            }
            val row = maxWidth - ActionRowGap
            buttonWidth(discardLabel) <= row * (DISCARD_WEIGHT / TOTAL_WEIGHT) &&
                buttonWidth(saveLabel) <= row * (SAVE_WEIGHT / TOTAL_WEIGHT)
        }

        if (sideBySide) {
            RemnaActionRow(modifier = Modifier.fillMaxWidth()) {
                RemnaButton(
                    label = discardLabel,
                    onClick = onDiscard,
                    variant = RemnaButtonVariant.Danger,
                    enabled = !saving,
                    modifier = Modifier.weight(DISCARD_WEIGHT),
                )
                RemnaButton(
                    label = saveLabel,
                    onClick = onSave,
                    loading = saving,
                    enabled = saveEnabled,
                    modifier = Modifier.weight(SAVE_WEIGHT),
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                RemnaButton(
                    label = saveLabel,
                    onClick = onSave,
                    loading = saving,
                    enabled = saveEnabled,
                    modifier = Modifier.fillMaxWidth(),
                )
                RemnaButton(
                    label = discardLabel,
                    onClick = onDiscard,
                    variant = RemnaButtonVariant.Danger,
                    enabled = !saving,
                    height = RemnaControlHeight.Secondary,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

// The same weights as the two buttons of a real draft.
private const val DISCARD_WEIGHT = 1f
private const val SAVE_WEIGHT = 1.8f
private const val TOTAL_WEIGHT = DISCARD_WEIGHT + SAVE_WEIGHT

// RemnaButton's horizontal padding and RemnaActionRow's gap. Both are private there.
private val ButtonSidePadding = 22.dp
private val ActionRowGap = 10.dp

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun SampleActionsPreview() {
    RemnaTheme {
        SampleActions(
            saveLabel = "Save to library",
            onSave = {},
            onDiscard = {},
            saving = false,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 320, fontScale = 1.3f)
@Composable
private fun SampleActionsStackedPreview() {
    RemnaTheme {
        SampleActions(
            saveLabel = "Save to library",
            onSave = {},
            onDiscard = {},
            saving = false,
            modifier = Modifier.padding(16.dp),
        )
    }
}
