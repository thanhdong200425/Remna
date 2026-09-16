@file:OptIn(ExperimentalTime::class)

package com.dong.remna.feature.library.ui.detail

import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dong.remna.R
import com.dong.remna.core.common.CalendarLabels
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaButtonVariant
import com.dong.remna.core.designsystem.components.RemnaCard
import com.dong.remna.core.designsystem.components.RemnaIconName
import com.dong.remna.core.designsystem.components.RemnaIconRow
import com.dong.remna.core.designsystem.components.RemnaTypeBadge
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.feature.library.ui.SavedItemPreviews
import kotlin.time.ExperimentalTime

/** Port of `expo/src/components/calendar-item-detail-screen.tsx`. */
@Composable
fun CalendarItemDetailRoute(itemId: String, onBack: () -> Unit, onDeleted: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel: SavedItemDetailViewModel =
        hiltViewModel<SavedItemDetailViewModel, SavedItemDetailViewModel.Factory>(
            creationCallback = { factory -> factory.create(AnalysisKind.Calendar, itemId) },
        )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(viewModel) { viewModel.events.collect { onDeleted() } }

    CalendarItemDetailScreen(
        uiState = uiState,
        onBack = onBack,
        onRetry = viewModel::reload,
        onToggleScreenshot = viewModel::toggleScreenshot,
        onDelete = viewModel::delete,
        onOpenInCalendar = { eventId -> context.startActivity(viewEventIntent(eventId)) },
        modifier = modifier,
    )
}

@Composable
internal fun CalendarItemDetailScreen(
    uiState: SavedItemDetailUiState,
    onBack: () -> Unit = {},
    onRetry: () -> Unit = {},
    onToggleScreenshot: () -> Unit = {},
    onDelete: () -> Unit = {},
    onOpenInCalendar: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var confirming by remember { mutableStateOf(false) }
    val event = uiState.item as? SavedItem.Event

    SavedItemDetailScaffold(
        uiState = uiState,
        title = stringResource(R.string.item_event_title),
        loadingLabel = stringResource(R.string.item_event_loading),
        screenshotLabel = stringResource(R.string.item_event_screenshot_label),
        deleteLabel = stringResource(R.string.item_delete_event),
        onBack = onBack,
        onRetry = onRetry,
        onToggleScreenshot = onToggleScreenshot,
        onDeleteClick = { confirming = true },
        modifier = modifier,
        secondaryAction = {
            RemnaButton(
                label = stringResource(R.string.item_open_in_calendar),
                onClick = { event?.let { onOpenInCalendar(it.androidEventId) } },
                variant = RemnaButtonVariant.Tonal,
                enabled = !uiState.busy,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        event ?: return@SavedItemDetailScaffold

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            RemnaTypeBadge(kind = AnalysisKind.Calendar)
            Text(text = event.title, style = RemnaTextStyles.ItemTitle, color = RemnaColors.Heading)
        }

        RemnaCard(padding = 16.dp, gap = 0.dp, modifier = Modifier.padding(vertical = 0.dp)) {
            // Every time below is rendered in the event's own timezone, which is what the user
            // agreed to when they saved it — not the zone the phone happens to be in now.
            RemnaIconRow(
                icon = RemnaIconName.Clock,
                primary = CalendarLabels.instantFull(event.startAt, event.timeZone),
                secondary = stringResource(
                    R.string.item_ends,
                    CalendarLabels.instantFull(event.endAt, event.timeZone),
                ),
            )
            RemnaIconRow(icon = RemnaIconName.Timezone, primary = event.timeZone.id)
            RemnaIconRow(icon = RemnaIconName.Pin, primary = event.location)
            RemnaIconRow(
                icon = RemnaIconName.Bell,
                primary = event.reminderMinutesBeforeStart?.let {
                    stringResource(R.string.item_reminder_minutes, it)
                } ?: stringResource(R.string.item_no_reminder),
            )
            RemnaIconRow(icon = RemnaIconName.Notes, primary = event.notes, last = true)
        }
    }

    if (confirming) {
        DeleteItemDialog(
            title = stringResource(R.string.item_delete_event_title),
            body = stringResource(R.string.item_delete_event_body),
            onConfirm = {
                confirming = false
                onDelete()
            },
            onDismiss = { confirming = false },
        )
    }
}

/**
 * `ACTION_VIEW` on the event's own content URI, which is what `openInCalendar()` does in
 * `expo/src/integrations/android-calendar.ts`. `NEW_TASK` because the calendar app opens as its own
 * task, not inside Remna's.
 */
private fun viewEventIntent(eventId: String): Intent = Intent(Intent.ACTION_VIEW).apply {
    data = Uri.withAppendedPath(CalendarContract.Events.CONTENT_URI, eventId)
    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun CalendarItemDetailPreview() {
    RemnaTheme {
        CalendarItemDetailScreen(
            uiState = SavedItemDetailUiState(item = SavedItemPreviews.event, loading = false),
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 300)
@Composable
private fun CalendarItemDetailLoadingPreview() {
    RemnaTheme { CalendarItemDetailScreen(uiState = SavedItemDetailUiState()) }
}
