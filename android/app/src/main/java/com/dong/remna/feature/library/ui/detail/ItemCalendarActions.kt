package com.dong.remna.feature.library.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dong.remna.R
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaButtonVariant
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaControlHeight
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.domain.handoff.HandOff
import com.dong.remna.core.ui.anki.openAppSettings
import com.dong.remna.core.ui.domainErrorMessage

/**
 * The buttons of a saved task or reminder: the calendar one, then the share one.
 *
 * [calendarEventId] decides the calendar button: "Open in calendar" for an event that exists, else
 * "Add to calendar". [canAddToCalendar] is false for a task with no due date, which has no event.
 */
@Composable
internal fun ItemCalendarActions(
    calendarEventId: String?,
    canAddToCalendar: Boolean,
    shareLabel: String,
    share: HandOff.ShareText,
    busy: Boolean,
    onAddToCalendar: () -> Unit,
    onHandOff: (HandOff) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (calendarEventId != null) {
            RemnaButton(
                label = stringResource(R.string.item_open_event_in_calendar),
                onClick = { onHandOff(HandOff.CalendarEvent(calendarEventId)) },
                variant = RemnaButtonVariant.Tonal,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            )
        } else if (canAddToCalendar) {
            RemnaButton(
                label = stringResource(R.string.item_add_to_calendar),
                onClick = onAddToCalendar,
                variant = RemnaButtonVariant.Tonal,
                loading = busy,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        RemnaButton(
            label = shareLabel,
            onClick = { onHandOff(share) },
            variant = RemnaButtonVariant.Tonal,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * What the body says about the calendar: that the item is in it, or why "Add to calendar" did not
 * work. A blocked permission gets a button to the system settings, the only place to turn it on.
 */
@Composable
internal fun ItemCalendarNotice(uiState: SavedItemDetailUiState, inCalendarText: String?) {
    val context = LocalContext.current
    val calendarError = uiState.calendarError
    when {
        uiState.calendarAccess == CalendarAccess.Blocked -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.item_calendar_permission_blocked),
                style = RemnaTextStyles.DetailSecondary,
                color = RemnaColors.Error,
            )
            RemnaButton(
                label = stringResource(R.string.calendar_permission_settings),
                onClick = { context.openAppSettings() },
                variant = RemnaButtonVariant.Tonal,
                height = RemnaControlHeight.Secondary,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        uiState.calendarAccess == CalendarAccess.Denied -> Text(
            text = stringResource(R.string.item_calendar_permission),
            style = RemnaTextStyles.DetailSecondary,
            color = RemnaColors.Error,
        )

        calendarError != null -> Text(
            text = calendarErrorMessage(calendarError),
            style = RemnaTextStyles.DetailSecondary,
            color = RemnaColors.Error,
        )

        inCalendarText != null -> Text(
            text = inCalendarText,
            style = RemnaTextStyles.ItemFootnote,
            color = RemnaColors.Muted,
        )
    }
}

/** The draft's calendar texts say "Create event", which is not the button on this screen. */
@Composable
private fun calendarErrorMessage(error: DomainError): String = when (error) {
    DomainError.CalendarWriteFailed -> stringResource(R.string.item_calendar_write_failed)
    DomainError.CalendarPermissionRequired -> stringResource(R.string.item_calendar_permission)
    else -> domainErrorMessage(error)
}
