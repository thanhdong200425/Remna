package com.dong.remna.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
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
 * Four states, in priority order: a validation error, a field the model was unsure of, a field
 * that has focus, and the plain rest state. The error, review and focus states all use a 2dp ring
 * so they read at a glance; the rest state uses 1dp. The focus ring is not in the Expo source. It
 * only changes the border, never the fill.
 */
data class RemnaFieldTone(val borderColor: Color, val borderWidth: Dp, val background: Color)

fun remnaFieldTone(error: String? = null, needsReview: Boolean = false, focused: Boolean = false): RemnaFieldTone =
    when {
        error != null -> RemnaFieldTone(RemnaColors.Error, 2.dp, RemnaColors.ErrorFieldFill)
        needsReview -> RemnaFieldTone(RemnaColors.WarningRing, 2.dp, RemnaColors.WarningFill)
        focused -> RemnaFieldTone(RemnaColors.Primary, 2.dp, RemnaColors.FieldFill)
        else -> RemnaFieldTone(RemnaColors.Outline, 1.dp, RemnaColors.FieldFill)
    }

/**
 * Applies a [RemnaFieldTone] to whatever the field's tap target is.
 *
 * [shape] is the field's rounded rectangle by default. The code input passes a circle.
 */
fun Modifier.fieldTone(tone: RemnaFieldTone, shape: Shape = RemnaRadii.FieldShape): Modifier = this
    .clip(shape)
    .background(tone.background)
    .border(tone.borderWidth, tone.borderColor, shape)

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
 *
 * @param trailing optional content at the end of the field, centred vertically in a single-line
 *   field. A multiline field puts it at the top.
 * @param secret hides the text and adds an eye button at the end that shows it again. The choice is
 *   kept across rotation but is never stored, so the text is hidden again on the next screen.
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
    secret: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    var revealed by rememberSaveable { mutableStateOf(false) }
    val tone = remnaFieldTone(error, needsReview, focused)
    val transformation = if (secret && !revealed) PasswordVisualTransformation() else VisualTransformation.None

    Column(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = modifier) {
        RemnaSectionLabel(text = label)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            interactionSource = interactionSource,
            // Muted rather than Heading when the field is read-only: the value is still the one that
            // counts, but nothing the user types here can change it.
            textStyle = RemnaTextStyles.FieldValue.copy(
                color = if (enabled) RemnaColors.Heading else RemnaColors.Muted,
            ),
            cursorBrush = SolidColor(RemnaColors.Primary),
            singleLine = !multiline,
            visualTransformation = transformation,
            keyboardOptions = KeyboardOptions(
                keyboardType = if (secret) KeyboardType.Password else keyboardType,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .fieldTone(tone)
                .defaultMinSize(minHeight = if (multiline) 76.dp else 48.dp)
                .padding(horizontal = 14.dp, vertical = if (multiline) 12.dp else 0.dp)
                .semantics { contentDescription = label },
            decorationBox = { field ->
                Row(
                    // A single-line field centres its text in 48dp; a multiline one starts at the
                    // top, matching `textAlignVertical` in the Expo style.
                    verticalAlignment = if (multiline) Alignment.Top else Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        contentAlignment = if (multiline) Alignment.TopStart else Alignment.CenterStart,
                        modifier = Modifier.weight(1f),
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
                    trailing?.invoke()
                    if (secret) {
                        RevealButton(revealed = revealed, onToggle = { revealed = !revealed })
                    }
                }
            },
        )
        RemnaFieldNote(error = error, needsReview = needsReview)
    }
}

/**
 * The eye at the end of a secret field.
 *
 * The touch area is 44dp wide, but the field only leaves 14dp at its end. The offset moves the
 * button into that space so the glyph lines up with the field's padding.
 */
@Composable
private fun RevealButton(revealed: Boolean, onToggle: () -> Unit) {
    val description = stringResource(if (revealed) R.string.field_hide_password else R.string.field_show_password)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset(x = 11.dp)
            .size(44.dp)
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics { contentDescription = description },
    ) {
        RemnaIcon(
            name = if (revealed) RemnaIconName.VisibilityOff else RemnaIconName.Visibility,
            size = 22.dp,
            tint = RemnaColors.Muted,
        )
    }
}

/** `fieldGap` from `form-field.tsx` — `spacing.small + 3`. The gap between stacked fields. */
val RemnaFieldGap: Dp = 11.dp

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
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
