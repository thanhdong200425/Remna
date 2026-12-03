package com.dong.remna.feature.onboarding.ui.acquisition

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dong.remna.R
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.onboarding.AcquisitionChannel
import com.dong.remna.core.ui.DarkSystemBars
import com.dong.remna.feature.onboarding.ui.intro.IntroBodyColor
import com.dong.remna.feature.onboarding.ui.intro.IntroButton
import com.dong.remna.feature.onboarding.ui.intro.IntroTitleStyle

/** The label of each answer. Brand names are not translated. */
@StringRes
internal fun AcquisitionChannel.label(): Int = when (this) {
    AcquisitionChannel.PlayStore -> R.string.acquisition_play_store
    AcquisitionChannel.TikTok -> R.string.acquisition_tiktok
    AcquisitionChannel.YouTube -> R.string.acquisition_youtube
    AcquisitionChannel.Instagram -> R.string.acquisition_instagram
    AcquisitionChannel.ProductHunt -> R.string.acquisition_product_hunt
    AcquisitionChannel.HackerNews -> R.string.acquisition_hacker_news
    AcquisitionChannel.Google -> R.string.acquisition_google
    AcquisitionChannel.AiChat -> R.string.acquisition_ai_chat
    AcquisitionChannel.Friend -> R.string.acquisition_friend
    AcquisitionChannel.Other -> R.string.acquisition_other
}

/**
 * "Where did you hear about Remnas?" after the intro, before the demo (vc11, 2026-12-03).
 *
 * The user chose: one answer, a Skip, and a text field for "Other", in the cobalt look of the intro.
 */
@Composable
fun AcquisitionScreen(modifier: Modifier = Modifier, viewModel: AcquisitionViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AcquisitionContent(
        state = state,
        onChannel = viewModel::onChannel,
        onNoteChanged = viewModel::onNoteChanged,
        onOtherSubmitted = viewModel::onOtherSubmitted,
        onSkip = viewModel::onSkip,
        modifier = modifier,
    )
}

/** The screen without its ViewModel, so a test and a preview can show it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AcquisitionContent(
    state: AcquisitionUiState,
    onChannel: (AcquisitionChannel) -> Unit,
    onNoteChanged: (String) -> Unit,
    onOtherSubmitted: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DarkSystemBars()
    Box(modifier = modifier.fillMaxSize().background(colorResource(R.color.brand_cobalt))) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    // Below Skip, so the title is never under it.
                    .padding(start = 24.dp, end = 24.dp, top = 56.dp, bottom = 12.dp),
            ) {
                Text(
                    text = stringResource(R.string.acquisition_title),
                    style = IntroTitleStyle,
                    color = Color.White,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = stringResource(R.string.acquisition_body),
                    style = RemnaTextStyles.ItemBody,
                    color = IntroBodyColor,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                ) {
                    state.channels.forEach { channel ->
                        ChannelChip(
                            label = stringResource(channel.label()),
                            selected = channel == AcquisitionChannel.Other && state.otherOpen,
                            onClick = { onChannel(channel) },
                        )
                    }
                }
                if (state.otherOpen) {
                    OtherField(value = state.note, onValueChange = onNoteChanged, onDone = onOtherSubmitted)
                }
            }
            if (state.otherOpen) {
                IntroButton(
                    label = stringResource(R.string.acquisition_continue),
                    onClick = onOtherSubmitted,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp),
                )
            }
        }

        Text(
            text = stringResource(R.string.onboarding_skip),
            style = RemnaTextStyles.TextButtonLabel,
            color = Color.White,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(end = 8.dp)
                .clickable(role = Role.Button, onClick = onSkip)
                .padding(horizontal = 14.dp, vertical = 13.dp),
        )
    }
}

/** A pill with a white ring. Selected ("Other" open): lime fill and ink text, like the intro button. */
@Composable
private fun ChannelChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    val shape = RemnaRadii.Pill
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .alpha(if (pressed) PRESSED_ALPHA else 1f)
            .clip(shape)
            .then(
                if (selected) {
                    Modifier.background(colorResource(R.color.brand_lime))
                } else {
                    Modifier.background(
                        Color.White.copy(alpha = 0.08f),
                    ).border(1.5.dp, Color.White.copy(alpha = 0.7f), shape)
                },
            )
            .clickable(interactionSource = interactionSource, indication = null, role = Role.Button) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        Text(
            text = label,
            style = RemnaTextStyles.ChipLabel,
            color = if (selected) colorResource(R.color.brand_ink) else Color.White,
        )
    }
}

/** The optional text for "Other": a white rounded field. It takes focus when it opens. */
@Composable
private fun OtherField(value: String, onValueChange: (String) -> Unit, onDone: () -> Unit) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    val hint = stringResource(R.string.acquisition_other_hint)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = RemnaTextStyles.FieldValue.copy(color = colorResource(R.color.brand_ink)),
        cursorBrush = SolidColor(colorResource(R.color.brand_cobalt)),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Sentences,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .focusRequester(focusRequester)
            .semantics { contentDescription = hint },
        decorationBox = { inner ->
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .heightIn(min = 52.dp)
                    .clip(RemnaRadii.FieldShape)
                    .background(Color.White)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = hint,
                        style = RemnaTextStyles.FieldValue,
                        color = colorResource(R.color.brand_ink).copy(alpha = 0.45f),
                    )
                }
                inner()
            }
        },
    )
}

private const val PRESSED_ALPHA = 0.85f

@Preview(widthDp = 360, heightDp = 780)
@Composable
private fun AcquisitionPreview() {
    RemnaTheme {
        AcquisitionContent(
            state = AcquisitionUiState(channels = AcquisitionChannel.entries),
            onChannel = {},
            onNoteChanged = {},
            onOtherSubmitted = {},
            onSkip = {},
        )
    }
}

@Preview(widthDp = 320, heightDp = 568, fontScale = 1.3f)
@Composable
private fun AcquisitionOtherPreview() {
    RemnaTheme {
        AcquisitionContent(
            state = AcquisitionUiState(channels = AcquisitionChannel.entries, otherOpen = true, note = "A blog"),
            onChannel = {},
            onNoteChanged = {},
            onOtherSubmitted = {},
            onSkip = {},
        )
    }
}
