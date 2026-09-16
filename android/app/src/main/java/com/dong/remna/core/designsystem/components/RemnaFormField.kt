package com.dong.remna.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dong.remna.R
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme

/**
 * How a field is ringed and filled. Port of `fieldTone` in `expo/src/components/ui/form-field.tsx`.
 *
 * Three states, in priority order: a validation error, a field the model was unsure of, and the
 * plain rest state. The error and review states both use a 2dp ring so they read at a glance;
 * the rest state uses 1dp.
 */
data class RemnaFieldTone(val borderColor: Color, val borderWidth: Dp, val background: Color)

fun remnaFieldTone(error: String? = null, needsReview: Boolean = false): RemnaFieldTone = when {
    error != null -> RemnaFieldTone(RemnaColors.Error, 2.dp, RemnaColors.ErrorFieldFill)
    needsReview -> RemnaFieldTone(RemnaColors.WarningRing, 2.dp, RemnaColors.WarningFill)
    else -> RemnaFieldTone(RemnaColors.Outline, 1.dp, RemnaColors.FieldFill)
}

/** Applies a [RemnaFieldTone] to whatever the field's tap target is. */
fun Modifier.fieldTone(tone: RemnaFieldTone): Modifier = this
    .clip(RemnaRadii.FieldShape)
    .background(tone.background)
    .border(tone.borderWidth, tone.borderColor, RemnaRadii.FieldShape)

/**
 * The line under a field: the validation error, or the model's own hedge. Port of `FieldNote`.
 *
 * Draws nothing when there is neither, which is why the caller does not have to branch.
 */
@Composable
fun RemnaFieldNote(modifier: Modifier = Modifier, error: String? = null, needsReview: Boolean = false) {
    when {
        error != null -> Text(
            text = error,
            style = RemnaTextStyles.FieldNote,
            color = RemnaColors.Error,
            modifier = modifier,
        )

        needsReview -> Text(
            text = stringResource(R.string.field_needs_review),
            style = RemnaTextStyles.FieldNote,
            color = RemnaColors.Warning,
            modifier = modifier,
        )

        else -> Unit
    }
}

/**
 * A labelled text field. Port of `FormField`.
 *
 * `BasicTextField` rather than Material's `OutlinedTextField`, for the same reason [RemnaButton]
 * avoids Material's `Button`: the design specifies the ring, the fill, the radius and the height,
 * and Material's own decoration box would have to be fought on every one of them.
 */
@Composable
fun RemnaFormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    error: String? = null,
    needsReview: Boolean = false,
    multiline: Boolean = false,
    enabled: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    val tone = remnaFieldTone(error, needsReview)

    Column(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = modifier) {
        RemnaSectionLabel(text = label)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            // Muted rather than Heading when the field is read-only: the value is still the one that
            // counts, but nothing the user types here can change it.
            textStyle = RemnaTextStyles.FieldValue.copy(
                color = if (enabled) RemnaColors.Heading else RemnaColors.Muted,
            ),
            cursorBrush = SolidColor(RemnaColors.Primary),
            singleLine = !multiline,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            modifier = Modifier
                .fillMaxWidth()
                .fieldTone(tone)
                .defaultMinSize(minHeight = if (multiline) 76.dp else 48.dp)
                .padding(horizontal = 14.dp, vertical = if (multiline) 12.dp else 0.dp)
                .semantics { contentDescription = label },
            decorationBox = { field ->
                Box(
                    // A single-line field centres its text in 48dp; a multiline one starts at the
                    // top, matching `textAlignVertical` in the Expo style.
                    contentAlignment = if (multiline) Alignment.TopStart else Alignment.CenterStart,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (value.isEmpty() && placeholder != null) {
                        Text(
                            text = placeholder,
                            style = RemnaTextStyles.FieldValue,
                            color = RemnaColors.IconMuted,
                        )
                    }
                    field()
                }
            },
        )
        RemnaFieldNote(error = error, needsReview = needsReview)
    }
}

/** `fieldGap` from `form-field.tsx` — `spacing.small + 3`. The gap between stacked fields. */
val RemnaFieldGap: Dp = 11.dp

@Preview(showBackground = true, backgroundColor = 0xFFE9ECF6, widthDp = 360)
@Composable
private fun RemnaFormFieldPreview() {
    RemnaTheme {
        Column(
            verticalArrangement = Arrangement.spacedBy(RemnaFieldGap),
            modifier = Modifier.padding(16.dp),
        ) {
            RemnaFormField(label = "Title", value = "Team planning", onValueChange = {})
            RemnaFormField(
                label = "Location",
                value = "",
                onValueChange = {},
                placeholder = "Add a place",
                needsReview = true,
            )
            RemnaFormField(
                label = "Notes",
                value = "",
                onValueChange = {},
                error = "Notes cannot be longer than 2000 characters.",
                multiline = true,
            )
        }
    }
}
