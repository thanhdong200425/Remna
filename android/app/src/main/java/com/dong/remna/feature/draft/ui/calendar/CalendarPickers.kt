package com.dong.remna.feature.draft.ui.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.dong.remna.R
import com.dong.remna.core.common.pickerDateTime
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaRadii
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/*
 * The date and time dialogs the draft form opens.
 *
 * `RemnaDateTimeField` deliberately has no picker inside it — its KDoc says the dialog belongs to
 * the screen that owns the date logic, which is this one. The field renders a formatted value and
 * reports a tap; these two turn that tap into a new value.
 */

/**
 * Material 3's date picker, seeded with the draft's own date.
 *
 * It speaks in UTC milliseconds regardless of where the user is, so both conversions here pin the
 * zone to UTC. That is not a shortcut: the value being picked is a **wall-clock date** with no zone
 * of its own, and running it through the device's zone would let a tap on the 8th come back as the
 * 7th for anyone west of Greenwich.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalTime::class)
@Composable
fun RemnaDatePickerDialog(
    date: String?,
    time: String?,
    now: LocalDateTime,
    onPicked: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val seed = pickerDateTime(date, time, now).date
    val state = rememberDatePickerState(
        initialSelectedDateMillis = seed.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds(),
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = state.selectedDateMillis
                    if (millis != null) {
                        onPicked(Instant.fromEpochMilliseconds(millis).toLocalDateTime(TimeZone.UTC).date)
                    }
                    onDismiss()
                },
            ) { Text(stringResource(R.string.dialog_ok)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_cancel)) }
        },
    ) {
        DatePicker(state = state)
    }
}

/**
 * Material 3 ships a `TimePicker` but no dialog around it, so this is the wrapper.
 *
 * `is24Hour` is left to the platform default, which follows the user's own clock setting — the same
 * thing `CalendarLabels` relies on, so the dial and the field agree.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemnaTimePickerDialog(
    date: String?,
    time: String?,
    now: LocalDateTime,
    onPicked: (LocalTime) -> Unit,
    onDismiss: () -> Unit,
) {
    val seed = pickerDateTime(date, time, now).time
    val state = rememberTimePickerState(initialHour = seed.hour, initialMinute = seed.minute)

    Dialog(onDismissRequest = onDismiss) {
        PickerDialogSurface(
            onDismiss = onDismiss,
            onConfirm = {
                onPicked(LocalTime(state.hour, state.minute))
                onDismiss()
            },
        ) {
            TimePicker(state = state)
        }
    }
}

/**
 * The card a bare `TimePicker` needs around it.
 *
 * `DatePickerDialog` brings its own; the time picker does not, so this reproduces the same shape —
 * rounded surface, picker, then Cancel and OK on the right — rather than letting the two dialogs in
 * one form look like they came from different apps.
 */
@Composable
private fun PickerDialogSurface(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(shape = RemnaRadii.HeroShape, color = RemnaColors.Card) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
        ) {
            content()
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            ) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.dialog_cancel)) }
                TextButton(onClick = onConfirm) { Text(stringResource(R.string.dialog_ok)) }
            }
        }
    }
}
