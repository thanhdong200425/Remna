package com.dong.remna.feature.draft.ui.calendar

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.dong.remna.R
import com.dong.remna.core.common.CalendarLabels
import com.dong.remna.core.common.formatDuration
import com.dong.remna.core.common.span
import com.dong.remna.core.common.toClockTime
import com.dong.remna.core.common.toIsoDate
import com.dong.remna.core.designsystem.components.RemnaActionRow
import com.dong.remna.core.designsystem.components.RemnaButton
import com.dong.remna.core.designsystem.components.RemnaButtonVariant
import com.dong.remna.core.designsystem.components.RemnaCard
import com.dong.remna.core.designsystem.components.RemnaChip
import com.dong.remna.core.designsystem.components.RemnaDateTimeField
import com.dong.remna.core.designsystem.components.RemnaDateTimeMode
import com.dong.remna.core.designsystem.components.RemnaFormField
import com.dong.remna.core.designsystem.components.RemnaHeaderAction
import com.dong.remna.core.designsystem.components.RemnaHeaderLeading
import com.dong.remna.core.designsystem.components.RemnaIcon
import com.dong.remna.core.designsystem.components.RemnaIconName
import com.dong.remna.core.designsystem.components.RemnaScreenHeader
import com.dong.remna.core.designsystem.components.RemnaSectionLabel
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaControlHeight
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.calendar.CalendarDraft
import com.dong.remna.core.domain.calendar.CalendarField
import com.dong.remna.core.domain.calendar.CalendarWarning
import com.dong.remna.core.domain.calendar.WritableCalendar
import com.dong.remna.core.ui.DemoHeader
import com.dong.remna.core.ui.DemoStep
import com.dong.remna.core.ui.SampleActions
import com.dong.remna.core.ui.domainErrorMessage
import com.dong.remna.feature.draft.ui.DiscardDialog
import com.dong.remna.feature.draft.ui.switchkind.KindSwitcher
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/**
 * The calendar draft, wired to its ViewModel. Port of `expo/src/components/calendar-draft-card.tsx`.
 *
 * One deliberate divergence, approved on 2026-09-13: Expo's primary button starts as **Continue**,
 * which only asks for the calendar permission and loads the list — it saves nothing, despite looking
 * like the button that does. Here the permission is requested as the screen opens, the calendar
 * chips are on screen from the start, and the button always means what it says.
 */
@Composable
fun DraftRoute(
    onSaved: (itemId: String, calendarTitle: String) -> Unit,
    onAlreadySaved: () -> Unit,
    onExpiredWithEvent: (eventRemoved: Boolean) -> Unit,
    onLeft: () -> Unit,
    onOpenChooseWord: () -> Unit,
    onOpenSwitchKind: () -> Unit,
    onSampleFinished: (saved: Boolean, demoSteps: Int) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DraftViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is DraftEvent.Saved -> onSaved(event.itemId, event.calendarTitle)
                DraftEvent.AlreadySaved -> onAlreadySaved()
                is DraftEvent.ExpiredWithEvent -> onExpiredWithEvent(event.eventRemoved)
                DraftEvent.Left -> onLeft()
                DraftEvent.OpenChooseWord -> onOpenChooseWord()
                is DraftEvent.SampleFinished -> onSampleFinished(event.saved, DemoStep.EVENT_TOTAL)
            }
        }
    }

    val requestCalendarPermission = rememberCalendarPermissionRequest(onResult = viewModel::onPermissionResult)

    // Asked once, as the screen appears. Every later attempt goes through the card's own button.
    LaunchedEffect(Unit) { requestCalendarPermission() }

    // Coming back from Settings is the one way the grant can change without this screen hearing
    // about it, so the answer is re-read whenever the screen returns to the foreground.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onResumed() }

    DraftScreen(
        uiState = uiState,
        onBack = onLeft,
        onDraftChange = viewModel::onDraftChange,
        onStartChange = viewModel::onStartChange,
        onToggleMore = viewModel::onToggleMore,
        onToggleScreenshot = viewModel::onToggleScreenshot,
        onTimeZoneSheetOpen = viewModel::onTimeZoneSheetOpen,
        onTimeZoneSheetDismiss = viewModel::onTimeZoneSheetDismiss,
        onTimeZoneChosen = viewModel::onTimeZoneChosen,
        onCalendarChosen = viewModel::onCalendarChosen,
        onConfirm = viewModel::onConfirm,
        onDiscardRequest = viewModel::onDiscardRequest,
        onDiscardDismiss = viewModel::onDiscardDismiss,
        onDiscardConfirm = viewModel::onDiscardConfirm,
        onPermissionRetry = requestCalendarPermission,
        modifier = modifier,
        onSkipDemo = viewModel::onSkipDemo,
        kindSwitcher = {
            KindSwitcher(
                onOpenSwitch = {
                    viewModel.onSwitchKindStarted()
                    onOpenSwitchKind()
                },
            )
        },
    )
}

/**
 * Hands back a function that asks for the two calendar permissions.
 *
 * A launcher rather than a one-shot effect, because **Try again has to ask again**. Re-reading the
 * grant is not enough: Android only changes it in response to a request or a trip to Settings, so a
 * button that merely re-checked would do nothing visible and look broken. Same shape as
 * `rememberScreenshotPicker` in intake, for the same reason.
 *
 * `shouldShowRequestPermissionRationale` is the only way to tell a refusal that can be asked again
 * from one Android will no longer show a dialog for, and it is only meaningful **after** a refusal —
 * which is why it is read in the result rather than before the request.
 */
@Composable
private fun rememberCalendarPermissionRequest(onResult: (granted: Boolean, canAskAgain: Boolean) -> Unit): () -> Unit {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        val granted = grants.values.all { it }
        val canAskAgain = activity != null && CALENDAR_PERMISSIONS.any { permission ->
            ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
        }
        onResult(granted, canAskAgain)
    }

    return remember(launcher) { { launcher.launch(CALENDAR_PERMISSIONS) } }
}

@Suppress("LongParameterList", "LongMethod")
@OptIn(ExperimentalMaterial3Api::class, ExperimentalTime::class)
@Composable
internal fun DraftScreen(
    uiState: CalendarDraftUiState,
    onBack: () -> Unit,
    onDraftChange: (CalendarDraft) -> Unit,
    onStartChange: (String?, String?) -> Unit,
    onToggleMore: () -> Unit,
    onToggleScreenshot: () -> Unit,
    onTimeZoneSheetOpen: () -> Unit,
    onTimeZoneSheetDismiss: () -> Unit,
    onTimeZoneChosen: (String) -> Unit,
    onCalendarChosen: (String) -> Unit,
    onConfirm: () -> Unit,
    onDiscardRequest: () -> Unit,
    onDiscardDismiss: () -> Unit,
    onDiscardConfirm: () -> Unit,
    onPermissionRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onSkipDemo: () -> Unit = {},
    now: LocalDateTime = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()),
    // The kind chips. A slot, so this screen can be drawn in a test or a preview without the
    // ViewModel the real chips bring with them.
    kindSwitcher: @Composable () -> Unit = {},
) {
    val draft = uiState.draft
    var openPicker by remember { mutableStateOf<DraftPicker?>(null) }
    // Read-only once the Android event exists: the server finalizes the draft it already reserved,
    // so an edit here would be thrown away. See CalendarDraftUiState.isLocked.
    val editable = !uiState.isLocked

    Column(modifier = modifier.fillMaxSize().background(RemnaColors.Background)) {
        if (uiState.isSample) {
            // The demo header has no place for the screenshot button. The user saw the sample one
            // step before.
            DemoHeader(
                step = DemoStep.EventDraft,
                title = stringResource(R.string.draft_title),
                help = stringResource(R.string.demo_event_help),
                leading = RemnaHeaderLeading.Back,
                onLeadingClick = onBack,
                onSkip = onSkipDemo,
            )
        } else {
            RemnaScreenHeader(
                title = stringResource(R.string.draft_title),
                onLeadingClick = onBack,
                action = uiState.screenshotUri?.let {
                    RemnaHeaderAction(
                        icon = RemnaIconName.Image,
                        label = stringResource(
                            if (uiState.showScreenshot) {
                                R.string.draft_hide_screenshot
                            } else {
                                R.string.draft_show_screenshot
                            },
                        ),
                        onClick = onToggleScreenshot,
                    )
                },
            )
        }

        if (draft == null) {
            // The flow is being read, or has just been emptied by a confirm. Either way the screen is
            // on its way somewhere else; showing a spinner here would flash for one frame.
            Box(modifier = Modifier.weight(1f))
            return@Column
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 2.dp, bottom = 16.dp),
        ) {
            kindSwitcher()

            if (uiState.showScreenshot && uiState.screenshotUri != null) {
                AsyncImage(
                    model = uiState.screenshotUri,
                    contentDescription = stringResource(R.string.draft_screenshot_label),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RemnaRadii.CardShape)
                        .background(RemnaColors.SurfaceTonal),
                )
            }

            draft.warnings.forEach { warning -> WarningBanner(warning) }

            RemnaCard(padding = 15.dp, gap = 11.dp) {
                RemnaFormField(
                    label = stringResource(R.string.draft_field_title),
                    value = draft.title.orEmpty(),
                    // Kept as "" rather than nulled: the validator's "Title is required." is the
                    // message for a blank title, and nulling it here would say the same thing twice.
                    onValueChange = { onDraftChange(draft.copy(title = it)) },
                    error = uiState.errors[CalendarField.Title],
                    needsReview = CalendarField.Title in uiState.needsReviewFields,
                    enabled = editable,
                )

                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RemnaDateTimeField(
                            label = stringResource(R.string.draft_field_date),
                            mode = RemnaDateTimeMode.Date,
                            displayValue = CalendarLabels.date(draft.startDate),
                            onClick = { openPicker = DraftPicker.StartDate },
                            error = uiState.errors[CalendarField.StartDate],
                            needsReview = CalendarField.StartDate in uiState.needsReviewFields,
                            enabled = editable,
                            modifier = Modifier.weight(1.4f),
                        )
                        RemnaDateTimeField(
                            label = stringResource(R.string.draft_field_start_time),
                            mode = RemnaDateTimeMode.Time,
                            displayValue = CalendarLabels.time(draft.startTime),
                            onClick = { openPicker = DraftPicker.StartTime },
                            error = uiState.errors[CalendarField.StartTime],
                            needsReview = CalendarField.StartTime in uiState.needsReviewFields,
                            enabled = editable,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    SummaryLine(draft)
                }

                RemnaFormField(
                    label = stringResource(R.string.draft_field_location),
                    value = draft.location.orEmpty(),
                    onValueChange = { onDraftChange(draft.copy(location = it.ifEmpty { null })) },
                    error = uiState.errors[CalendarField.Location],
                    needsReview = CalendarField.Location in uiState.needsReviewFields,
                    enabled = editable,
                )

                ReminderChips(draft = draft, onDraftChange = onDraftChange, enabled = editable)

                MoreDisclosure(showMore = uiState.showMore, onToggleMore = onToggleMore)

                if (uiState.showMore) {
                    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RemnaDateTimeField(
                                label = stringResource(R.string.draft_field_end_date),
                                mode = RemnaDateTimeMode.Date,
                                displayValue = CalendarLabels.date(draft.endDate),
                                onClick = { openPicker = DraftPicker.EndDate },
                                error = uiState.errors[CalendarField.EndDate],
                                needsReview = CalendarField.EndDate in uiState.needsReviewFields,
                                enabled = editable,
                                modifier = Modifier.weight(1.4f),
                            )
                            RemnaDateTimeField(
                                label = stringResource(R.string.draft_field_end_time),
                                mode = RemnaDateTimeMode.Time,
                                displayValue = CalendarLabels.time(draft.endTime),
                                onClick = { openPicker = DraftPicker.EndTime },
                                error = uiState.errors[CalendarField.EndTime],
                                needsReview = CalendarField.EndTime in uiState.needsReviewFields,
                                enabled = editable,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        // A field that opens the sheet, rather than Expo's free-text box.
                        RemnaDateTimeField(
                            label = stringResource(R.string.draft_field_timezone),
                            mode = RemnaDateTimeMode.TimeZone,
                            displayValue = draft.timeZone,
                            onClick = onTimeZoneSheetOpen,
                            error = uiState.errors[CalendarField.TimeZone],
                            needsReview = CalendarField.TimeZone in uiState.needsReviewFields,
                            enabled = editable,
                        )
                        RemnaFormField(
                            label = stringResource(R.string.draft_field_notes),
                            value = draft.notes.orEmpty(),
                            onValueChange = { onDraftChange(draft.copy(notes = it.ifEmpty { null })) },
                            error = uiState.errors[CalendarField.Notes],
                            needsReview = CalendarField.Notes in uiState.needsReviewFields,
                            multiline = true,
                            enabled = editable,
                            keyboardType = KeyboardType.Text,
                        )
                    }
                }
            }

            CalendarSection(
                uiState = uiState,
                onCalendarChosen = onCalendarChosen,
                onPermissionRetry = onPermissionRetry,
                enabled = editable,
            )

            if (uiState.hasPendingFinalization) {
                Text(
                    text = stringResource(R.string.draft_pending_notice),
                    style = RemnaTextStyles.Body,
                    color = RemnaColors.Warning,
                )
            }
            if (uiState.showInvalidNotice) {
                Text(
                    text = stringResource(R.string.draft_invalid),
                    style = RemnaTextStyles.Body,
                    color = RemnaColors.Error,
                )
            }
            uiState.error?.let { error ->
                Text(text = domainErrorMessage(error), style = RemnaTextStyles.Body, color = RemnaColors.Error)
            }
        }

        val actionsModifier = Modifier.padding(16.dp).padding(top = 12.dp).navigationBarsPadding()
        // Never disabled by validation: tapping with errors showing is how the user is told which
        // field is wrong, and a dead button explains nothing. Expo makes the same call.
        val confirmEnabled = uiState.canConfirm || uiState.errors.isNotEmpty()
        if (uiState.isSample) {
            SampleActions(
                saveLabel = stringResource(if (uiState.isRetry) R.string.draft_retry else R.string.sample_save),
                onSave = onConfirm,
                onDiscard = onDiscardRequest,
                saving = uiState.saving,
                saveEnabled = confirmEnabled,
                modifier = actionsModifier,
            )
        } else {
            RemnaActionRow(modifier = actionsModifier) {
                RemnaButton(
                    label = stringResource(R.string.draft_discard),
                    onClick = onDiscardRequest,
                    variant = RemnaButtonVariant.Danger,
                    enabled = !uiState.saving,
                    modifier = Modifier.weight(1f),
                )
                RemnaButton(
                    label = stringResource(if (uiState.isRetry) R.string.draft_retry else R.string.draft_create),
                    onClick = onConfirm,
                    loading = uiState.saving,
                    enabled = confirmEnabled,
                    modifier = Modifier.weight(1.8f),
                )
            }
        }
    }

    openPicker?.let { picker ->
        DraftPickerDialog(
            picker = picker,
            draft = draft,
            now = now,
            onStartChange = onStartChange,
            onDraftChange = onDraftChange,
            onDismiss = { openPicker = null },
        )
    }

    if (uiState.showTimeZoneSheet && draft != null) {
        TimeZoneSheet(
            selectedId = draft.timeZone,
            onChosen = onTimeZoneChosen,
            onDismiss = onTimeZoneSheetDismiss,
        )
    }

    if (uiState.showDiscardDialog) {
        DiscardDialog(
            hasPendingFinalization = uiState.hasPendingFinalization,
            onConfirm = onDiscardConfirm,
            onDismiss = onDiscardDismiss,
        )
    }
}

/** Which of the four date and time fields opened a dialog. */
internal enum class DraftPicker { StartDate, StartTime, EndDate, EndTime }

@Composable
private fun DraftPickerDialog(
    picker: DraftPicker,
    draft: CalendarDraft?,
    now: LocalDateTime,
    onStartChange: (String?, String?) -> Unit,
    onDraftChange: (CalendarDraft) -> Unit,
    onDismiss: () -> Unit,
) {
    if (draft == null) return

    when (picker) {
        DraftPicker.StartDate -> RemnaDatePickerDialog(
            date = draft.startDate,
            time = draft.startTime,
            now = now,
            onPicked = { onStartChange(toIsoDate(it), draft.startTime) },
            onDismiss = onDismiss,
        )

        DraftPicker.StartTime -> RemnaTimePickerDialog(
            date = draft.startDate,
            time = draft.startTime,
            now = now,
            onPicked = { onStartChange(draft.startDate, toClockTime(it)) },
            onDismiss = onDismiss,
        )

        // Editing an end never moves the start, so these go through the plain path.
        DraftPicker.EndDate -> RemnaDatePickerDialog(
            date = draft.endDate,
            time = draft.endTime,
            now = now,
            onPicked = { onDraftChange(draft.copy(endDate = toIsoDate(it))) },
            onDismiss = onDismiss,
        )

        DraftPicker.EndTime -> RemnaTimePickerDialog(
            date = draft.endDate,
            time = draft.endTime,
            now = now,
            onPicked = { onDraftChange(draft.copy(endTime = toClockTime(it))) },
            onDismiss = onDismiss,
        )
    }
}

/** `Ends 10:30 AM · 1 hr · Asia/Ho_Chi_Minh`, with any part that has no value simply left out. */
@Composable
private fun SummaryLine(draft: CalendarDraft) {
    val endsAt = CalendarLabels.time(draft.endTime)?.let { stringResource(R.string.draft_summary_ends, it) }
    val summary = listOfNotNull(endsAt, formatDuration(span(draft)), draft.timeZone)
        .joinToString(stringResource(R.string.draft_summary_separator))

    if (summary.isEmpty()) return
    Text(text = summary, style = RemnaTextStyles.RowSubtitle, color = RemnaColors.Muted)
}

/**
 * None / 10 min / 30 min / 1 hr, plus a fifth chip when the model returned something else.
 *
 * There is no free-text entry, so a value outside the presets can only be shown, never typed back
 * once the user taps away from it. Expo behaves the same way, and the default is always whatever the
 * server sent — the client never invents a reminder.
 */
@Composable
private fun ReminderChips(draft: CalendarDraft, onDraftChange: (CalendarDraft) -> Unit, enabled: Boolean) {
    val current = draft.reminderMinutesBeforeStart
    val presets = buildList {
        add(null to stringResource(R.string.draft_reminder_none))
        add(REMINDER_TEN to stringResource(R.string.draft_reminder_minutes, REMINDER_TEN))
        add(REMINDER_THIRTY to stringResource(R.string.draft_reminder_minutes, REMINDER_THIRTY))
        add(REMINDER_HOUR to stringResource(R.string.draft_reminder_hour))
        if (current != null && current !in setOf(REMINDER_TEN, REMINDER_THIRTY, REMINDER_HOUR)) {
            add(current to stringResource(R.string.draft_reminder_minutes, current))
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        RemnaSectionLabel(text = stringResource(R.string.draft_reminder))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.forEach { (minutes, label) ->
                RemnaChip(
                    label = label,
                    selected = current == minutes,
                    onClick = { onDraftChange(draft.copy(reminderMinutesBeforeStart = minutes)) },
                    modifier = Modifier.weight(1f),
                    enabled = enabled,
                )
            }
        }
    }
}

@Composable
private fun MoreDisclosure(showMore: Boolean, onToggleMore: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().height(44.dp).clickable(onClick = onToggleMore),
    ) {
        Text(
            text = stringResource(if (showMore) R.string.draft_more_hide else R.string.draft_more_show),
            style = RemnaTextStyles.SectionAction,
            color = RemnaColors.PrimaryInk,
        )
        RemnaIcon(
            name = if (showMore) RemnaIconName.ChevronUp else RemnaIconName.ChevronDown,
            size = 20.dp,
            tint = RemnaColors.PrimaryInk,
        )
    }
}

/**
 * Either the calendars to choose between, or the reason there are none.
 *
 * The blocked branch is the one that matters. Android stops showing the permission dialog after the
 * second refusal, so "Try again" would be a button that does nothing — the only way back is Remna's
 * own page in Settings, and the copy says so.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CalendarSection(
    uiState: CalendarDraftUiState,
    onCalendarChosen: (String) -> Unit,
    onPermissionRetry: () -> Unit,
    enabled: Boolean,
) {
    val context = LocalContext.current

    when (uiState.permission) {
        CalendarPermissionState.Granted -> {
            if (uiState.calendars.isEmpty()) return
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                RemnaSectionLabel(text = stringResource(R.string.draft_add_to_calendar))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    uiState.calendars.forEach { calendar ->
                        RemnaChip(
                            label = calendar.title,
                            selected = calendar.id == uiState.selectedCalendarId,
                            onClick = { onCalendarChosen(calendar.id) },
                            enabled = enabled,
                        )
                    }
                }
                uiState.fallbackCalendarTitle?.let { title ->
                    Text(
                        text = stringResource(R.string.draft_calendar_fallback, title),
                        style = RemnaTextStyles.Body,
                        color = RemnaColors.Muted,
                    )
                }
            }
        }

        CalendarPermissionState.Unknown -> Unit

        CalendarPermissionState.Denied, CalendarPermissionState.Blocked -> {
            val blocked = uiState.permission == CalendarPermissionState.Blocked
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RemnaRadii.CardShape)
                    .background(RemnaColors.WarningSoft)
                    .padding(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.calendar_permission_title),
                    style = RemnaTextStyles.SectionHeading,
                    color = RemnaColors.Heading,
                )
                Text(
                    text = stringResource(
                        if (blocked) R.string.calendar_permission_blocked else R.string.calendar_permission_body,
                    ),
                    style = RemnaTextStyles.Body,
                    color = RemnaColors.Body,
                )
                RemnaButton(
                    label = stringResource(
                        if (blocked) R.string.calendar_permission_settings else R.string.calendar_permission_retry,
                    ),
                    onClick = {
                        if (blocked) context.openAppSettings() else onPermissionRetry()
                    },
                    variant = RemnaButtonVariant.Tonal,
                    height = RemnaControlHeight.Secondary,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun WarningBanner(warning: CalendarWarning) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RemnaRadii.FieldShape)
            .background(RemnaColors.WarningSoft)
            .padding(horizontal = 13.dp, vertical = 10.dp),
    ) {
        RemnaIcon(name = RemnaIconName.Alert, size = 17.dp, tint = RemnaColors.Warning)
        Text(
            text = stringResource(warning.messageRes()),
            style = RemnaTextStyles.FieldNote,
            color = RemnaColors.Body,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun CalendarWarning.messageRes(): Int = when (this) {
    CalendarWarning.MultipleEvents -> R.string.warning_multiple_events
    CalendarWarning.PastStart -> R.string.warning_past_start
    CalendarWarning.AllDayNeedsTime -> R.string.warning_all_day_needs_time
    CalendarWarning.RecurrenceReducedToSingle -> R.string.warning_recurrence_reduced
}

private val CALENDAR_PERMISSIONS = arrayOf(
    android.Manifest.permission.READ_CALENDAR,
    android.Manifest.permission.WRITE_CALENDAR,
)

private const val REMINDER_TEN = 10
private const val REMINDER_THIRTY = 30
private const val REMINDER_HOUR = 60

private fun android.content.Context.findActivity(): android.app.Activity? {
    var current = this
    while (current is android.content.ContextWrapper) {
        if (current is android.app.Activity) return current
        current = current.baseContext
    }
    return null
}

private fun android.content.Context.openAppSettings() {
    startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}

@Preview(showBackground = true, widthDp = 360, heightDp = 900)
@Composable
private fun DraftScreenPreview() {
    RemnaTheme {
        DraftScreen(
            uiState = previewState(),
            onBack = {}, onDraftChange = {}, onStartChange = { _, _ -> }, onToggleMore = {},
            onToggleScreenshot = {}, onTimeZoneSheetOpen = {}, onTimeZoneSheetDismiss = {},
            onTimeZoneChosen = {}, onCalendarChosen = {}, onConfirm = {}, onDiscardRequest = {},
            onDiscardDismiss = {}, onDiscardConfirm = {}, onPermissionRetry = {},
            now = PREVIEW_NOW,
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 900)
@Composable
private fun DraftScreenBlockedPreview() {
    RemnaTheme {
        DraftScreen(
            uiState = previewState().copy(
                permission = CalendarPermissionState.Blocked,
                calendars = emptyList(),
                selectedCalendarId = null,
            ),
            onBack = {}, onDraftChange = {}, onStartChange = { _, _ -> }, onToggleMore = {},
            onToggleScreenshot = {}, onTimeZoneSheetOpen = {}, onTimeZoneSheetDismiss = {},
            onTimeZoneChosen = {}, onCalendarChosen = {}, onConfirm = {}, onDiscardRequest = {},
            onDiscardDismiss = {}, onDiscardConfirm = {}, onPermissionRetry = {},
            now = PREVIEW_NOW,
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 900)
@Composable
private fun DraftScreenRetryPreview() {
    RemnaTheme {
        DraftScreen(
            uiState = previewState().copy(hasPendingFinalization = true, showMore = true),
            onBack = {}, onDraftChange = {}, onStartChange = { _, _ -> }, onToggleMore = {},
            onToggleScreenshot = {}, onTimeZoneSheetOpen = {}, onTimeZoneSheetDismiss = {},
            onTimeZoneChosen = {}, onCalendarChosen = {}, onConfirm = {}, onDiscardRequest = {},
            onDiscardDismiss = {}, onDiscardConfirm = {}, onPermissionRetry = {},
            now = PREVIEW_NOW,
        )
    }
}

private val PREVIEW_NOW = LocalDateTime.parse("2026-09-02T08:00")

private fun previewState() = CalendarDraftUiState(
    draft = CalendarDraft(
        title = "Team planning",
        startDate = "2026-09-02",
        startTime = "09:30",
        endDate = "2026-09-02",
        endTime = "10:30",
        timeZone = "Asia/Ho_Chi_Minh",
        location = "Room 4",
        reminderMinutesBeforeStart = 30,
        needsReviewFields = listOf(CalendarField.StartTime),
        warnings = listOf(CalendarWarning.PastStart),
    ),
    calendars = listOf(
        WritableCalendar(id = "1", title = "Personal", accountName = "me@example.com", isPrimary = true),
        WritableCalendar(id = "2", title = "Work", accountName = "me@work.example", isPrimary = false),
    ),
    selectedCalendarId = "1",
    permission = CalendarPermissionState.Granted,
    screenshotUri = null,
)
