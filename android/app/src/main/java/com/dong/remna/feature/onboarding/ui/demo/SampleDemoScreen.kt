package com.dong.remna.feature.onboarding.ui.demo

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.dong.remna.R
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaCard
import com.dong.remna.core.designsystem.components.RemnaIconButton
import com.dong.remna.core.designsystem.components.RemnaIconName
import com.dong.remna.core.designsystem.components.RemnaTextButton
import com.dong.remna.core.designsystem.components.RemnaTextButtonTone
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.analysis.SampleKind
import com.dong.remna.core.ui.KindSticker
import com.dong.remna.core.ui.KindStickerImage
import com.dong.remna.feature.onboarding.ui.samples.SamplePickerScreen
import com.dong.remna.feature.onboarding.ui.samples.SamplePickerUiState

/**
 * The demo before Sign in (2026-11-25): pick a sample, watch Remnas "read" it, see the result.
 *
 * The result is written by hand and labelled "Example". The real AI needs an access token, so it
 * reads the user's own screenshot after Sign in. Both "Try it with your screenshot" and Skip open
 * Sign in.
 */
@Composable
fun SampleDemoRoute(modifier: Modifier = Modifier, viewModel: SampleDemoViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    SampleDemoScreen(
        uiState = uiState,
        onSampleChosen = viewModel::onSampleChosen,
        onBackToSamples = viewModel::onBackToSamples,
        onTryOwnScreenshot = viewModel::onTryOwnScreenshot,
        onSkip = viewModel::onSkip,
        modifier = modifier,
    )
}

@Composable
internal fun SampleDemoScreen(
    uiState: SampleDemoUiState,
    onSampleChosen: (SampleKind) -> Unit,
    onBackToSamples: () -> Unit,
    onTryOwnScreenshot: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val screenshotUri = uiState.screenshotUri
    if (screenshotUri == null) {
        SamplePickerScreen(
            uiState = SamplePickerUiState(preparing = uiState.preparing, error = uiState.error),
            fromChecklist = false,
            onSampleChosen = onSampleChosen,
            onSkip = onSkip,
            onBack = {},
            body = stringResource(R.string.sample_demo_body),
            modifier = modifier,
        )
        return
    }

    // System Back goes to the two samples, like the round back button.
    BackHandler(onBack = onBackToSamples)

    Column(modifier = modifier.fillMaxSize().background(RemnaColors.Background)) {
        DemoTopBar(onBack = onBackToSamples, onSkip = onSkip)

        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 4.dp, bottom = 16.dp),
        ) {
            Text(
                text = stringResource(
                    if (uiState.reading) R.string.sample_demo_reading else R.string.sample_demo_result_title,
                ),
                style = DemoTitleStyle,
                color = RemnaColors.Heading,
                modifier = Modifier.semantics { heading() },
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (uiState.reading) ReadingImageHeight else ResultImageHeight)
                    .clip(RemnaRadii.CardShape)
                    .background(RemnaColors.SurfaceTonal)
                    .border(1.dp, ImageBorder, RemnaRadii.CardShape),
            ) {
                AsyncImage(
                    model = screenshotUri,
                    contentDescription = stringResource(R.string.sample_demo_image_label),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            when (val result = uiState.result) {
                null -> Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        color = RemnaColors.Primary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.sample_demo_reading),
                        style = RemnaTextStyles.Body,
                        color = RemnaColors.Muted,
                    )
                }

                else -> {
                    ResultCard(result = result)
                    Text(
                        text = stringResource(R.string.sample_demo_note),
                        style = RemnaTextStyles.FieldNote,
                        color = RemnaColors.Muted,
                    )
                }
            }
        }

        if (uiState.result != null) {
            RemnaButton(
                label = stringResource(R.string.sample_demo_try_own),
                onClick = onTryOwnScreenshot,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp),
            )
        }
    }
}

@Composable
private fun DemoTopBar(onBack: () -> Unit, onSkip: () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(52.dp)
            .padding(start = 16.dp, end = 20.dp),
    ) {
        RemnaIconButton(
            icon = RemnaIconName.Back,
            label = stringResource(R.string.header_back),
            onClick = onBack,
        )
        RemnaTextButton(
            label = stringResource(R.string.onboarding_skip),
            onClick = onSkip,
            tone = RemnaTextButtonTone.Muted,
        )
    }
}

@Composable
private fun ResultCard(result: SampleDemoResult) {
    val isEvent = result is SampleDemoResult.Event
    RemnaCard(gap = 12.dp, modifier = Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            KindStickerImage(
                kind = if (isEvent) KindSticker.Event else KindSticker.Word,
                size = 36.dp,
                shadow = false,
            )
            Text(
                text = stringResource(if (isEvent) R.string.sample_demo_kind_event else R.string.sample_demo_kind_word),
                style = RemnaTextStyles.SectionLabel,
                color = RemnaColors.Muted,
                modifier = Modifier.weight(1f),
            )
            ExampleBadge()
        }

        when (result) {
            is SampleDemoResult.Event -> {
                Text(text = result.title, style = RemnaTextStyles.ItemTitle, color = RemnaColors.Heading)
                ResultField(label = stringResource(R.string.sample_demo_when), value = "${result.date}\n${result.time}")
                ResultField(label = stringResource(R.string.sample_demo_where), value = result.place)
            }

            is SampleDemoResult.Word -> {
                Text(text = result.word, style = RemnaTextStyles.ItemTitle, color = RemnaColors.Heading)
                ResultField(
                    label = stringResource(R.string.sample_demo_meaning),
                    value = stringResource(R.string.sample_demo_word_meaning),
                )
                ResultField(label = stringResource(R.string.sample_demo_sentence), value = result.sentence)
            }
        }
    }
}

@Composable
private fun ResultField(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = label, style = RemnaTextStyles.FieldNote, color = RemnaColors.Muted)
        Text(text = value, style = RemnaTextStyles.FieldValue, color = RemnaColors.Body)
    }
}

/** Says that the AI did not read this. The result is written by hand. */
@Composable
private fun ExampleBadge() {
    Text(
        text = stringResource(R.string.sample_demo_example),
        style = RemnaTextStyles.BadgeLabel,
        color = RemnaColors.PrimaryInk,
        modifier = Modifier
            .clip(RemnaRadii.Pill)
            .background(RemnaColors.PrimarySoft)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

private val DemoTitleStyle = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight.Bold,
    fontSize = 20.sp,
    lineHeight = 24.sp,
    letterSpacing = (-0.2).sp,
)

private val ReadingImageHeight = 360.dp
private val ResultImageHeight = 200.dp
private val ImageBorder = Color(0x14141A26)

@Preview(showBackground = true, widthDp = 360, heightDp = 780)
@Composable
private fun SampleDemoResultPreview() {
    RemnaTheme {
        SampleDemoScreen(
            uiState = SampleDemoUiState(
                screenshotUri = "file:///sample.png",
                result = SampleDemoResult.Event(
                    title = "Northside Design Meetup",
                    date = "Saturday, December 5, 2026",
                    time = "6:30 PM – 9:00 PM",
                    place = "The Foundry, 44 Bridge St",
                ),
            ),
            onSampleChosen = {},
            onBackToSamples = {},
            onTryOwnScreenshot = {},
            onSkip = {},
        )
    }
}
