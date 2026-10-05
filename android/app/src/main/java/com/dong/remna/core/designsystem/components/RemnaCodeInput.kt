package com.dong.remna.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme

/**
 * Six circles over one text field, so paste and autofill still work.
 *
 * The field itself draws nothing; the circles are the decoration. Digits only, six at most. The
 * next empty circle takes the primary ring unless the whole code is rejected, in which case every
 * circle uses the error tone.
 */
@Composable
fun RemnaCodeInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: Boolean = false,
) {
    val focusRequester = remember { FocusRequester() }
    BasicTextField(
        value = value,
        onValueChange = { raw -> onValueChange(raw.filter(Char::isDigit).take(CODE_LENGTH)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        singleLine = true,
        cursorBrush = SolidColor(androidx.compose.ui.graphics.Color.Transparent),
        textStyle = RemnaTextStyles.FieldValue.copy(color = androidx.compose.ui.graphics.Color.Transparent),
        modifier = modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .semantics { contentDescription = label },
        decorationBox = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                repeat(CODE_LENGTH) { index ->
                    val digit = value.getOrNull(index)?.toString().orEmpty()
                    val active = !error && index == value.length && value.length < CODE_LENGTH
                    val tone = when {
                        error -> remnaFieldTone(error = " ")
                        active -> remnaFieldTone(focused = true)
                        else -> remnaFieldTone()
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.weight(1f).aspectRatio(1f).fieldTone(tone, CircleShape),
                    ) {
                        Text(
                            text = digit,
                            style = RemnaTextStyles.FieldValue.copy(fontWeight = FontWeight.SemiBold, fontSize = 20.sp),
                            color = RemnaColors.Heading,
                        )
                    }
                }
            }
        },
    )
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
}

private const val CODE_LENGTH = 6

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun RemnaCodeInputPreview() {
    RemnaTheme {
        RemnaCodeInput(
            value = "482",
            onValueChange = {},
            label = "Verification code",
            modifier = Modifier.padding(16.dp),
        )
    }
}
