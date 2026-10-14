package com.dong.remna.feature.draft.ui.switchkind

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.dong.remna.core.designsystem.components.RemnaScreenHeader
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.ui.ScanOverlay
import com.dong.remna.core.ui.SkeletonCard
import com.dong.remna.core.ui.domainErrorMessage
import com.dong.remna.feature.draft.ui.DiscardDialog

private val ImageHeight = 356.dp

/**
 * The wait between two drafts of one screenshot. New in step 1b; there is no Expo counterpart.
 *
 * It replaces the draft screen rather than covering it, and that is the reason it is a screen and
 * not a spinner on a chip: while the model reads the screenshot again, there is no Save button to
 * press and no field to edit, so nothing can race the switch.
 *
 * @param onSwitched the draft is on this kind now.
 * @param onNothingFound the screenshot holds nothing of the first kind; the draft is still on the
 *   second.
 * @param onScanLimitReached the user has no scan left this week; the draft is still on this kind.
 * @param onExpired the draft is gone on the server.
 * @param onLeft discarded, or there was nothing to switch.
 * @param onBack the header's back arrow. Leaves the flow on disk, so Home offers Resume and the
 *   switch is sent again from there.
 */
@Composable
fun SwitchKindRoute(
    onSwitched: (AnalysisKind) -> Unit,
    onNothingFound: (asked: AnalysisKind, backTo: AnalysisKind) -> Unit,
    onScanLimitReached: (backTo: AnalysisKind) -> Unit,
    onExpired: () -> Unit,
    onLeft: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SwitchKindViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is SwitchKindEvent.Switched -> onSwitched(event.kind)
                is SwitchKindEvent.NothingFound -> onNothingFound(event.asked, event.backTo)
                is SwitchKindEvent.ScanLimitReached -> onScanLimitReached(event.backTo)
                SwitchKindEvent.Expired -> onExpired()
                SwitchKindEvent.Left -> onLeft()
            }
        }
    }

    SwitchKindScreen(
        uiState = uiState,
        onBack = onBack,
        onRetry = viewModel::onRetry,
        onDiscardRequest = viewModel::onDiscardRequest,
        onDiscardDismiss = viewModel::onDiscardDismiss,
        onDiscardConfirm = viewModel::onDiscardConfirm,
        modifier = modifier,
    )
}

/**
 * The same picture as Preview while it analyzes: the screenshot under the scan line, and a card
 * taking shape below it.
 *
 * The two buttons appear only after a failure. While the switch runs there is nothing to choose —
 * the back arrow is always there, and it keeps the flow.
 */
@Composable
internal fun SwitchKindScreen(
    uiState: SwitchKindUiState,
    onBack: () -> Unit = {},
    onRetry: () -> Unit = {},
    onDiscardRequest: () -> Unit = {},
    onDiscardDismiss: () -> Unit = {},
    onDiscardConfirm: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize().background(RemnaColors.Background)) {
        RemnaScreenHeader(
            title = when (uiState.target) {
                AnalysisKind.Calendar -> stringResource(R.string.switch_kind_title_calendar)
                AnalysisKind.Vocabulary -> stringResource(R.string.switch_kind_title_vocabulary)
                AnalysisKind.Place -> stringResource(R.string.switch_kind_title_place)
                AnalysisKind.Contact -> stringResource(R.string.switch_kind_title_contact)
                AnalysisKind.Task -> stringResource(R.string.switch_kind_title_task)
                AnalysisKind.Reminder -> stringResource(R.string.switch_kind_title_reminder)
                AnalysisKind.Note -> stringResource(R.string.switch_kind_title_note)
                null -> null
            },
            onLeadingClick = onBack,
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 2.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ImageHeight)
                    .clip(RemnaRadii.CardShape)
                    .background(RemnaColors.SurfaceTonal),
            ) {
                AsyncImage(
                    model = uiState.screenshotUri,
                    contentDescription = stringResource(R.string.preview_image_label),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
                if (uiState.switching) ScanOverlay(imageHeight = ImageHeight)
            }

            if (uiState.switching) SkeletonCard(modifier = Modifier.fillMaxWidth())

            uiState.error?.let { error ->
                Text(text = domainErrorMessage(error), style = RemnaTextStyles.Body, color = RemnaColors.Error)
            }
        }

        if (uiState.error != null) {
            RemnaActionRow(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
            ) {
                RemnaButton(
                    label = stringResource(R.string.discard_confirm),
                    onClick = onDiscardRequest,
                    variant = RemnaButtonVariant.Outlined,
                    modifier = Modifier.weight(1f),
                )
                RemnaButton(
                    label = stringResource(R.string.switch_kind_retry),
                    onClick = onRetry,
                    modifier = Modifier.weight(1.8f),
                )
            }
        }
    }

    if (uiState.showDiscardDialog) {
        // A switch is only possible before the Android event exists, so there is never one to delete.
        DiscardDialog(hasPendingFinalization = false, onConfirm = onDiscardConfirm, onDismiss = onDiscardDismiss)
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun SwitchKindScreenSwitchingPreview() {
    RemnaTheme {
        SwitchKindScreen(uiState = SwitchKindUiState(target = AnalysisKind.Vocabulary, switching = true))
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun SwitchKindScreenFailedPreview() {
    RemnaTheme {
        SwitchKindScreen(
            uiState = SwitchKindUiState(target = AnalysisKind.Calendar, error = DomainError.Network),
        )
    }
}
