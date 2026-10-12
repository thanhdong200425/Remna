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
import com.dong.remna.feature.library.ui.dueLabel
import kotlinx.datetime.TimeZone
import kotlin.time.ExperimentalTime

/** The screen of a saved task. New in step 4. */
@Composable
fun TaskItemDetailRoute(itemId: String, onBack: () -> Unit, onDeleted: () -> Unit, modifier: Modifier = Modifier) {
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

    TaskItemDetailScreen(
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
internal fun TaskItemDetailScreen(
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
    val task = uiState.item as? SavedItem.Task
    val due = task?.dueLabel()
    val share = task?.let {
        shareText(it.title, due?.let { label -> stringResource(R.string.share_task_due, label) }, it.note)
    }

    SavedItemDetailScaffold(
        uiState = uiState,
        title = stringResource(R.string.item_task_title),
        loadingLabel = stringResource(R.string.item_task_loading),
        screenshotLabel = stringResource(R.string.item_task_screenshot_label),
        deleteLabel = stringResource(R.string.item_delete_task),
        onBack = onBack,
        onRetry = onRetry,
        onToggleScreenshot = onToggleScreenshot,
        onDeleteClick = { confirming = true },
        modifier = modifier,
        secondaryAction = if (task != null && share != null) {
            {
                ItemCalendarActions(
                    calendarEventId = task.calendarEventId,
                    canAddToCalendar = task.dueDate != null,
                    shareLabel = stringResource(R.string.item_send_to_todo_app),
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
        task ?: return@SavedItemDetailScaffold

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            RemnaTypeBadge(kind = AnalysisKind.Task)
            Text(text = task.title, style = RemnaTextStyles.ItemTitle, color = RemnaColors.Heading)
        }

        RemnaCard(padding = 16.dp, gap = 0.dp) {
            RemnaIconRow(
                icon = RemnaIconName.Clock,
                primary = due ?: stringResource(R.string.item_task_no_due),
                // The zone is shown only with a time: a date alone is the same day everywhere.
                secondary = if (task.dueTime != null) task.timeZone.id else null,
                last = task.note == null,
            )
            RemnaIconRow(icon = RemnaIconName.Notes, primary = task.note, last = true)
        }

        ItemCalendarNotice(
            uiState = uiState,
            inCalendarText = when {
                task.calendarEventId == null -> null
                task.dueTime == null -> stringResource(R.string.item_in_calendar_all_day)
                else -> stringResource(R.string.item_in_calendar)
            },
        )

        Text(
            text = stringResource(
                R.string.item_saved_on,
                CalendarLabels.dateLong(task.createdAt, TimeZone.currentSystemDefault()),
            ),
            style = RemnaTextStyles.ItemFootnote,
            color = RemnaColors.Muted,
        )
    }

    if (confirming) {
        DeleteItemDialog(
            title = stringResource(R.string.item_delete_task_title),
            body = stringResource(R.string.item_delete_task_body),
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
private fun TaskItemDetailPreview() {
    RemnaTheme {
        TaskItemDetailScreen(uiState = SavedItemDetailUiState(item = SavedItemPreviews.task, loading = false))
    }
}
