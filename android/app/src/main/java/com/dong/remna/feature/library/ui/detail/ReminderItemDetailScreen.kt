@file:OptIn(ExperimentalTime::class)

package com.dong.remna.feature.library.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dong.remna.R
import com.dong.remna.core.common.CalendarLabels
import com.dong.remna.core.designsystem.components.RemnaCard
import com.dong.remna.core.designsystem.components.RemnaIconName
import com.dong.remna.core.designsystem.components.RemnaIconRow
import com.dong.remna.core.designsystem.components.RemnaTypeBadge
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.handoff.HandOff
import com.dong.remna.core.domain.handoff.shareText
import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.ui.calendar.rememberCalendarPermissionRequest
import com.dong.remna.core.ui.handoff.open
import com.dong.remna.feature.library.ui.SavedItemPreviews
import kotlinx.datetime.TimeZone
import kotlin.time.ExperimentalTime

/** The screen of a saved reminder. New in step 4. It works like the screen of a saved task. */
@Composable
fun ReminderItemDetailRoute(itemId: String, onBack: () -> Unit, onDeleted: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel: SavedItemDetailViewModel =
        hiltViewModel<SavedItemDetailViewModel, SavedItemDetailViewModel.Factory>(
            creationCallback = { factory -> factory.create(itemId) },
        )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val requestCalendarPermission = rememberCalendarPermissionRequest(viewModel::onCalendarPermissionResult)

    LaunchedEffect(viewModel) { viewModel.events.collect { onDeleted() } }
    LifecycleResumeEffect(viewModel) {
        viewModel.checkCalendarEvent()
        onPauseOrDispose {}
    }

    ReminderItemDetailScreen(
        uiState = uiState,
        onBack = onBack,
        onRetry = viewModel::reload,
        onToggleScreenshot = viewModel::toggleScreenshot,
        onDelete = viewModel::delete,
        onAddToCalendar = { if (!viewModel.addToCalendar()) requestCalendarPermission() },
        onHandOff = { handOff -> viewModel.onHandOffResult(opened = context.open(handOff)) },
        modifier = modifier,
    )
}

@Composable
internal fun ReminderItemDetailScreen(
    uiState: SavedItemDetailUiState,
    onBack: () -> Unit = {},
    onRetry: () -> Unit = {},
    onToggleScreenshot: () -> Unit = {},
    onDelete: () -> Unit = {},
    onAddToCalendar: () -> Unit = {},
    onHandOff: (HandOff) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var confirming by remember { mutableStateOf(false) }
    val reminder = uiState.item as? SavedItem.Reminder
    val moment = reminder?.let { CalendarLabels.localDateTime(it.date, it.time) }
    val share = reminder?.let {
        shareText(it.title, stringResource(R.string.share_reminder_at, moment.orEmpty()), it.note)
    }

    SavedItemDetailScaffold(
        uiState = uiState,
        title = stringResource(R.string.item_reminder_title),
        loadingLabel = stringResource(R.string.item_reminder_loading),
        screenshotLabel = stringResource(R.string.item_reminder_screenshot_label),
        deleteLabel = stringResource(R.string.item_delete_reminder),
        onBack = onBack,
        onRetry = onRetry,
        onToggleScreenshot = onToggleScreenshot,
        onDeleteClick = { confirming = true },
        modifier = modifier,
        secondaryAction = if (reminder != null && share != null) {
            {
                ItemCalendarActions(
                    calendarEventId = reminder.calendarEventId,
                    canAddToCalendar = true,
                    shareLabel = stringResource(R.string.item_send_to_reminder_app),
                    share = share,
                    busy = uiState.busy,
                    onAddToCalendar = onAddToCalendar,
                    onHandOff = onHandOff,
                )
            }
        } else {
            null
        },
    ) {
        reminder ?: return@SavedItemDetailScaffold

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            RemnaTypeBadge(kind = AnalysisKind.Reminder)
            Text(text = reminder.title, style = RemnaTextStyles.ItemTitle, color = RemnaColors.Heading)
        }

        RemnaCard(padding = 16.dp, gap = 0.dp) {
            RemnaIconRow(
                icon = RemnaIconName.Bell,
                primary = moment,
                secondary = reminder.timeZone.id,
                last = reminder.note == null,
            )
            RemnaIconRow(icon = RemnaIconName.Notes, primary = reminder.note, last = true)
        }

        ItemCalendarNotice(
            uiState = uiState,
            inCalendarText = if (reminder.calendarEventId != null) stringResource(R.string.item_in_calendar) else null,
        )

        Text(
            text = stringResource(
                R.string.item_saved_on,
                CalendarLabels.dateLong(reminder.createdAt, TimeZone.currentSystemDefault()),
            ),
            style = RemnaTextStyles.ItemFootnote,
            color = RemnaColors.Muted,
        )
    }

    if (confirming) {
        DeleteItemDialog(
            title = stringResource(R.string.item_delete_reminder_title),
            body = stringResource(R.string.item_delete_reminder_body),
            onConfirm = {
                confirming = false
                onDelete()
            },
            onDismiss = { confirming = false },
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun ReminderItemDetailPreview() {
    RemnaTheme {
        ReminderItemDetailScreen(uiState = SavedItemDetailUiState(item = SavedItemPreviews.reminder, loading = false))
    }
}
