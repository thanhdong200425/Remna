package com.dong.remna.feature.onboarding.ui.samples

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
import com.dong.remna.R
import com.dong.remna.core.designsystem.components.RemnaScreenHeader
import com.dong.remna.core.designsystem.components.RemnaTextButton
import com.dong.remna.core.designsystem.components.RemnaTextButtonTone
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaShadows
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.analysis.SampleKind
import com.dong.remna.core.domain.analysis.ScreenshotSource
import com.dong.remna.core.ui.KindSticker
import com.dong.remna.core.ui.KindStickerImage

/**
 * One tile of the picker.
 *
 * The picker lists only the kinds that work in this build (user decision, 2026-10-10). A new kind
 * gets a tile when it has a sample: add it to [SampleKind] and to this list.
 */
private data class SampleTile(
    val kind: SampleKind,
    val sticker: KindSticker,
    @StringRes val title: Int,
    @StringRes val subtitle: Int,
)

private val SampleTiles = listOf(
    SampleTile(SampleKind.Event, KindSticker.Event, R.string.sample_event_title, R.string.sample_event_subtitle),
    SampleTile(SampleKind.Word, KindSticker.Word, R.string.sample_word_title, R.string.sample_word_subtitle),
)

/**
 * "Try it with a sample": the first screen after the first sign-in, and the "Try a sample" row of
 * the Home checklist.
 *
 * One tap on a tile starts the demo. Remnas draws the sample screenshot itself and analyzes it
 * with the real AI, like a screenshot of the user.
 *
 * @param fromChecklist opened from Home: a back button instead of Skip.
 */
@Composable
fun SamplePickerRoute(
    fromChecklist: Boolean,
    onStartSample: (ScreenshotSource) -> Unit,
    onSkipped: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SamplePickerViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is SamplePickerEvent.StartSample -> onStartSample(event.source)
                SamplePickerEvent.Skipped -> onSkipped()
            }
        }
    }

    SamplePickerScreen(
        uiState = uiState,
        fromChecklist = fromChecklist,
        onSampleChosen = viewModel::onSampleChosen,
        onSkip = viewModel::onSkip,
        onBack = onBack,
        modifier = modifier,
    )
}

/**
 * @param body the sentence under the title. The demo before Sign in has its own: it does not use
 *   the real AI.
 */
@Composable
internal fun SamplePickerScreen(
    uiState: SamplePickerUiState,
    fromChecklist: Boolean,
    onSampleChosen: (SampleKind) -> Unit,
    onSkip: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    body: String = stringResource(R.string.samples_body),
) {
    Column(modifier = modifier.fillMaxSize().background(RemnaColors.Background)) {
        if (fromChecklist) {
            RemnaScreenHeader(onLeadingClick = onBack)
        } else {
            Row(
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(52.dp)
                    .padding(horizontal = 20.dp),
            ) {
                RemnaTextButton(
                    label = stringResource(R.string.onboarding_skip),
                    onClick = onSkip,
                    tone = RemnaTextButtonTone.Muted,
                )
            }
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 4.dp, bottom = 24.dp)
                .navigationBarsPadding(),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.samples_title),
                    style = PickerTitleStyle,
                    color = RemnaColors.Heading,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = body,
                    style = RemnaTextStyles.ItemBody,
                    color = RemnaColors.Muted,
                )
            }

            SampleTiles.chunked(TILES_IN_A_ROW).forEach { row ->
                // The row is as tall as its tallest tile, so both tiles end on the same line.
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                ) {
                    row.forEach { tile ->
                        SampleTileCard(
                            tile = tile,
                            preparing = uiState.preparing == tile.kind,
                            enabled = uiState.preparing == null,
                            onClick = { onSampleChosen(tile.kind) },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                    // An odd tile at the end keeps the width of one column.
                    repeat(TILES_IN_A_ROW - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }

            if (uiState.error != null) {
                Text(
                    text = stringResource(R.string.sample_failed),
                    style = RemnaTextStyles.Body,
                    color = RemnaColors.Error,
                )
            }
        }
    }
}

@Composable
private fun SampleTileCard(
    tile: SampleTile,
    preparing: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = modifier
            // The other tile fades while one sample is being drawn.
            .alpha(if (enabled || preparing) 1f else DISABLED_ALPHA)
            .dropShadow(RemnaRadii.CardShape, RemnaShadows.Card)
            .clip(RemnaRadii.CardShape)
            .background(RemnaColors.Card)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 12.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(76.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(colorResource(R.color.brand_cobalt)),
        ) {
            if (preparing) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
            } else {
                KindStickerImage(kind = tile.sticker, size = 52.dp, shadow = false)
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = stringResource(tile.title),
            style = RemnaTextStyles.SectionAction,
            color = RemnaColors.Heading,
            // Two lines for every tile, so the second line of text starts at the same height.
            minLines = 2,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
        Text(
            text = stringResource(tile.subtitle),
            style = RemnaTextStyles.FieldNote,
            color = RemnaColors.Muted,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
    }
}

private val PickerTitleStyle = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight.Bold,
    fontSize = 20.sp,
    lineHeight = 24.sp,
    letterSpacing = (-0.2).sp,
)

private const val TILES_IN_A_ROW = 2
private const val DISABLED_ALPHA = 0.5f

@Preview(showBackground = true, widthDp = 360, heightDp = 780)
@Composable
private fun SamplePickerScreenPreview() {
    RemnaTheme {
        SamplePickerScreen(
            uiState = SamplePickerUiState(),
            fromChecklist = false,
            onSampleChosen = {},
            onSkip = {},
            onBack = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun SamplePickerScreenFromChecklistPreview() {
    RemnaTheme {
        SamplePickerScreen(
            uiState = SamplePickerUiState(preparing = SampleKind.Word),
            fromChecklist = true,
            onSampleChosen = {},
            onSkip = {},
            onBack = {},
        )
    }
}
