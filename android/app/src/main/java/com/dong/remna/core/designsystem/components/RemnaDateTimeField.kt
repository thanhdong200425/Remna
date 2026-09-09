package com.dong.remna.core.designsystem.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dong.remna.R
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme

/** Whether the field stands for a date or a time. Port of `date-time-field.tsx`'s `mode`. */
enum class RemnaDateTimeMode {
    Date,
    Time,
}

/**
 * A tap target that opens a picker. Port of `expo/src/components/ui/date-time-field.tsx`.
 *
 * The Expo component branches on `Platform.OS`, keeping a typed field for the web export; that
 * branch has no successor here — this app is Android only, so only the Android arm is ported.
 *
 * The picker itself is **not** part of this primitive. The Expo version reaches straight for
 * `DateTimePickerAndroid`; the Compose equivalent is a dialog belonging to the draft screen, and it
 * arrives with M2 along with the date logic it needs. Until then the caller owns [onClick] and
 * hands back the formatted [displayValue], which keeps every `java.time` decision in one place
 * instead of half of it living in a design-system component.
 *
 * @param displayValue the already-formatted label, or null for "nothing picked yet".
 */
@Composable
fun RemnaDateTimeField(
    label: String,
    mode: RemnaDateTimeMode,
    displayValue: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    needsReview: Boolean = false,
) {
    val tone = remnaFieldTone(error, needsReview)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val placeholder = stringResource(
        if (mode == RemnaDateTimeMode.Date) R.string.field_pick_date else R.string.field_pick_time,
    )
    val hint = stringResource(
        if (mode == RemnaDateTimeMode.Date) R.string.field_date_picker_hint else R.string.field_time_picker_hint,
    )

    Column(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = modifier) {
        RemnaSectionLabel(text = label)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .alpha(if (pressed) PRESSED_ALPHA else 1f)
                .fieldTone(tone)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClickLabel = hint,
                    onClick = onClick,
                )
                .padding(horizontal = 14.dp),
        ) {
            RemnaIcon(
                name = if (mode == RemnaDateTimeMode.Date) RemnaIconName.Calendar else RemnaIconName.Clock,
                size = 18.dp,
                tint = if (needsReview) RemnaColors.Warning else RemnaColors.Muted,
            )
            Text(
                text = displayValue ?: placeholder,
                style = RemnaTextStyles.DateTimeValue.copy(
                    fontWeight = if (needsReview) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = if (displayValue != null) RemnaColors.Heading else RemnaColors.IconMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        RemnaFieldNote(error = error, needsReview = needsReview)
    }
}

private const val PRESSED_ALPHA = 0.8f

@Preview(showBackground = true, backgroundColor = 0xFFE9ECF6, widthDp = 360)
@Composable
private fun RemnaDateTimeFieldPreview() {
    RemnaTheme {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            RemnaDateTimeField(
                label = "Start date",
                mode = RemnaDateTimeMode.Date,
                displayValue = "Fri, 6 Sep",
                onClick = {},
                modifier = Modifier.weight(1f),
            )
            RemnaDateTimeField(
                label = "Start time",
                mode = RemnaDateTimeMode.Time,
                displayValue = null,
                onClick = {},
                needsReview = true,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
