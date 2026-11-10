package com.dong.remna.feature.intake.ui.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.dong.remna.R
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.designsystem.components.RemnaActionRow
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaButtonVariant
import com.dong.remna.core.designsystem.components.RemnaEmptyArt
import com.dong.remna.core.designsystem.components.RemnaEmptyState
import com.dong.remna.core.designsystem.components.RemnaHeaderLeading
import com.dong.remna.core.designsystem.components.RemnaIcon
import com.dong.remna.core.designsystem.components.RemnaIconName
import com.dong.remna.core.designsystem.components.RemnaScreenHeader
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.analysis.SampleKind
import com.dong.remna.core.domain.usage.Plan
import com.dong.remna.core.domain.usage.ScanUsage
import com.dong.remna.core.ui.DemoHeader
import com.dong.remna.core.ui.DemoStep
import com.dong.remna.core.ui.ScanOverlay
import com.dong.remna.core.ui.SkeletonCard
import com.dong.remna.core.ui.domainErrorMessage
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** `expo/src/components/preview-screen.tsx`'s `IMAGE_HEIGHT`. */
private val ImageHeight = 356.dp

/**
 * The last screen before anything is uploaded. Port of `preview-screen.tsx`.
 *
 * Its whole job is the promise in the copy: the screenshot stays on the device until the user taps
 * Analyze. That is why the upload has a confirmation screen at all rather than starting the moment
 * a share arrives.
 *
 * The Expo version carries a guard that sends the user home whenever `pendingScreenshot` goes null,
 * plus a pathname check to stop that guard racing its own navigation. Neither is ported: here every
 * path that empties the flow — analyze, cancel — is one this screen started and answers with a
 * navigation event, so there is no state change to catch up with.
 */
@Composable
fun PreviewRoute(
    onOpenDraft: (AnalysisKind) -> Unit,
    onOpenSavedItem: (PreviewEvent.OpenSavedItem) -> Unit,
    onGoHome: () -> Unit,
    onChooseAnotherScreenshot: () -> Unit,
    onSampleFinished: (saved: Boolean, demoSteps: Int) -> Unit,
    onScanLimitReached: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PreviewViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is PreviewEvent.OpenDraft -> onOpenDraft(event.kind)
                is PreviewEvent.OpenSavedItem -> onOpenSavedItem(event)
                PreviewEvent.GoHome -> onGoHome()
                is PreviewEvent.SampleAlreadySaved -> onSampleFinished(true, DemoStep.totalFor(event.kind))
                PreviewEvent.ScanLimitReached -> onScanLimitReached()
            }
        }
    }

    PreviewScreen(
        uiState = uiState,
        onAnalyze = viewModel::analyze,
        onCancel = viewModel::cancel,
        onChooseAnotherScreenshot = onChooseAnotherScreenshot,
        modifier = modifier,
    )
}

@Composable
internal fun PreviewScreen(
    uiState: PreviewUiState,
    onAnalyze: () -> Unit,
    onCancel: () -> Unit,
    onChooseAnotherScreenshot: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize().background(RemnaColors.Background)) {
        if (uiState.nothingFound != null) {
            NothingFoundContent(
                error = uiState.nothingFound,
                scanUsage = uiState.scanUsage,
                onCancel = onCancel,
                onChooseAnotherScreenshot = onChooseAnotherScreenshot,
            )
            return@Column
        }

        val title = stringResource(
            if (uiState.analyzing) R.string.preview_title_analyzing else R.string.preview_title_review,
        )
        val sample = uiState.sample
        if (sample != null) {
            DemoHeader(
                step = DemoStep.preview(sample),
                title = title,
                help = stringResource(
                    if (uiState.analyzing) R.string.preview_intro_analyzing else R.string.demo_preview_help,
                ),
                leading = RemnaHeaderLeading.Close,
                onLeadingClick = onCancel,
                // Skip, Cancel and the close button do the same thing here: they discard the
                // sample and open Home.
                onSkip = onCancel,
            )
        } else {
            RemnaScreenHeader(title = title, leading = RemnaHeaderLeading.Close, onLeadingClick = onCancel)
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 2.dp),
        ) {
            // In the demo, the sentence in the header takes the place of this one.
            if (sample == null) {
                Text(
                    text = stringResource(
                        if (uiState.analyzing) R.string.preview_intro_analyzing else R.string.preview_intro,
                    ),
                    style = RemnaTextStyles.Body,
                    color = RemnaColors.OnPrimarySoftMuted,
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ImageHeight)
                    .clip(RemnaRadii.CardShape)
                    .background(RemnaColors.SurfaceTonal)
                    .border(1.dp, IMAGE_BORDER, RemnaRadii.CardShape),
            ) {
                AsyncImage(
                    model = uiState.screenshotUri,
                    contentDescription = stringResource(R.string.preview_image_label),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
                if (uiState.analyzing) ScanOverlay(imageHeight = ImageHeight)
            }

            if (uiState.analyzing) {
                SkeletonCard(modifier = Modifier.fillMaxWidth())
            } else {
                NoticeRow(icon = RemnaIconName.Lock, text = stringResource(R.string.preview_privacy))
            }

            uiState.error?.let { error ->
                Text(text = domainErrorMessage(error), style = RemnaTextStyles.Body, color = RemnaColors.Error)
            }
        }

        RemnaActionRow(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
        ) {
            RemnaButton(
                label = stringResource(R.string.preview_cancel),
                onClick = onCancel,
                variant = RemnaButtonVariant.Outlined,
                enabled = !uiState.analyzing,
                modifier = Modifier.weight(1f),
            )
            RemnaButton(
                // "Retry" only after a failure the user can do something about. The Expo screen
                // makes the same swap for the same reason: the button has to say whether the last
                // attempt counted.
                label = stringResource(
                    if (uiState.error != null) R.string.preview_retry else R.string.preview_analyze,
                ),
                onClick = onAnalyze,
                loading = uiState.analyzing,
                modifier = Modifier.weight(1.8f),
            )
        }
    }
}

/**
 * The end of the road: the image was readable but held no event and no word.
 *
 * There is no Retry here, and that is the point — the backend deletes the upload before answering
 * this way, so the only useful next step is a different screenshot.
 *
 * The row above the buttons says that no scan was used:
 * - The server gives the scan back for this answer, but testers thought the scan was lost.
 * - With [scanUsage], the row also says how many scans are left. Without it (the usage never
 *   loaded), it says only "No scan used."
 * - The user chose this row on 2026-11-10 (option B of three rendered options).
 */
@Composable
private fun ColumnScope.NothingFoundContent(
    error: DomainError,
    scanUsage: ScanUsage?,
    onCancel: () -> Unit,
    onChooseAnotherScreenshot: () -> Unit,
) {
    RemnaScreenHeader(leading = RemnaHeaderLeading.Close, onLeadingClick = onCancel)
    Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f).padding(horizontal = 34.dp)) {
        RemnaEmptyState(
            art = RemnaEmptyArt.Unsupported,
            title = stringResource(R.string.preview_unsupported_title),
            body = domainErrorMessage(error),
        )
    }
    NoticeRow(
        icon = RemnaIconName.Check,
        text = if (scanUsage == null) {
            stringResource(R.string.preview_no_scan_used)
        } else {
            stringResource(R.string.preview_no_scan_used_left, scanUsage.left, scanUsage.limit)
        },
        modifier = Modifier.padding(horizontal = 20.dp),
    )
    RemnaActionRow(
        modifier = Modifier
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
    ) {
        RemnaButton(
            label = stringResource(R.string.preview_back_home),
            onClick = onCancel,
            variant = RemnaButtonVariant.Outlined,
            modifier = Modifier.weight(1f),
        )
        RemnaButton(
            label = stringResource(R.string.preview_try_another),
            onClick = onChooseAnotherScreenshot,
            modifier = Modifier.weight(1.8f),
        )
    }
}

/** A white row with a calm icon: the privacy promise, and the "no scan used" line. */
@Composable
private fun NoticeRow(icon: RemnaIconName, text: String, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(NOTICE_SHAPE)
            .background(RemnaColors.Card)
            .padding(12.dp),
    ) {
        RemnaIcon(name = icon, size = 19.dp, tint = RemnaColors.Success)
        Text(
            text = text,
            style = RemnaTextStyles.FieldNote,
            color = RemnaColors.Body,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Both literal in the Expo stylesheet: a 16dp corner and a border tone used nowhere else. */
private val NOTICE_SHAPE = RoundedCornerShape(16.dp)
private val IMAGE_BORDER = Color(0xFFD9DCE8)

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun PreviewScreenIdlePreview() {
    RemnaTheme {
        PreviewScreen(
            uiState = PreviewUiState(screenshotUri = null),
            onAnalyze = {},
            onCancel = {},
            onChooseAnotherScreenshot = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun PreviewScreenAnalyzingPreview() {
    RemnaTheme {
        PreviewScreen(
            uiState = PreviewUiState(screenshotUri = null, analyzing = true),
            onAnalyze = {},
            onCancel = {},
            onChooseAnotherScreenshot = {},
        )
    }
}

@OptIn(ExperimentalTime::class)
@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun PreviewScreenNothingFoundPreview() {
    RemnaTheme {
        PreviewScreen(
            uiState = PreviewUiState(
                nothingFound = DomainError.Api(
                    status = 422,
                    code = "UNSUPPORTED_SCREENSHOT",
                    message = "Remnas found nothing to save in this screenshot.",
                ),
                scanUsage = ScanUsage(
                    plan = Plan.Free,
                    used = 1,
                    limit = 3,
                    resetsAt = Instant.parse("2026-11-16T00:00:00Z"),
                ),
            ),
            onAnalyze = {},
            onCancel = {},
            onChooseAnotherScreenshot = {},
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun PreviewScreenDemoPreview() {
    RemnaTheme {
        PreviewScreen(
            uiState = PreviewUiState(screenshotUri = null, sample = SampleKind.Event),
            onAnalyze = {},
            onCancel = {},
            onChooseAnotherScreenshot = {},
        )
    }
}
