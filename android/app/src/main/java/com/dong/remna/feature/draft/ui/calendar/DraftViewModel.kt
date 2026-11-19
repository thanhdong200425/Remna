package com.dong.remna.feature.draft.ui.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.common.FieldMessage
import com.dong.remna.core.common.shiftedEnd
import com.dong.remna.core.common.span
import com.dong.remna.core.common.toClockTime
import com.dong.remna.core.common.toIsoDate
import com.dong.remna.core.common.validateCalendarDraft
import com.dong.remna.core.common.zoneOf
import com.dong.remna.core.data.calendar.AndroidCalendars
import com.dong.remna.core.datastore.SelectedCalendarStore
import com.dong.remna.core.domain.analysis.AnalysisFlowRepository
import com.dong.remna.core.domain.analysis.DraftAnalysis
import com.dong.remna.core.domain.calendar.CalendarDraft
import com.dong.remna.core.domain.calendar.CalendarField
import com.dong.remna.core.domain.calendar.ConfirmOutcome
import com.dong.remna.core.domain.calendar.WritableCalendar
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * How far Remna has got with the two calendar permissions.
 *
 * [Blocked] is not a worse [Denied] — it is a different screen. Android stops showing the system
 * dialog after the second refusal, so offering "Try again" there would be a button that does
 * nothing; the only way back is the app's own page in Settings.
 */
enum class CalendarPermissionState { Unknown, Granted, Denied, Blocked }

/**
 * One flat state class, as `android/CLAUDE.md` requires — flat rather than `Loading | Success |
 * Error`, because this screen has to show a form, a spinner and a failure at the same time.
 */
data class CalendarDraftUiState(
    val draft: CalendarDraft? = null,
    val screenshotUri: String? = null,
    /** Locally computed, recalculated on every edit. Keyed by the same fields the backend uses. */
    val errors: Map<CalendarField, FieldMessage> = emptyMap(),
    val calendars: List<WritableCalendar> = emptyList(),
    val selectedCalendarId: String? = null,
    /** Names the calendar Remna fell back to when the remembered one is no longer on the phone. */
    val fallbackCalendarTitle: String? = null,
    val permission: CalendarPermissionState = CalendarPermissionState.Unknown,
    val saving: Boolean = false,
    val showMore: Boolean = false,
    val showScreenshot: Boolean = false,
    val showDiscardDialog: Boolean = false,
    val showTimeZoneSheet: Boolean = false,
    /** True once an event exists on the device, which changes both the button and the discard copy. */
    val hasPendingFinalization: Boolean = false,
    val error: DomainError? = null,
    /** Set when the user confirmed with errors showing, cleared on the next edit. */
    val showInvalidNotice: Boolean = false,
    /** An onboarding sample: the screen shows the demo header, and Save and Discard end the demo. */
    val isSample: Boolean = false,
) {
    val needsReviewFields: Set<CalendarField> get() = draft?.needsReviewFields?.toSet().orEmpty()

    /** Expo's `Continue` label is gone with the one-tap confirm; only these two remain. */
    val isRetry: Boolean get() = hasPendingFinalization

    /**
     * Whether the form is read-only.
     *
     * Once the Android event exists, the server finalizes the draft it stored during the
     * reservation, so nothing typed here can reach the saved item or the event. Leaving the fields
     * editable would let the user change text that is then quietly thrown away. Discard is the way
     * out: it deletes the event and the draft, and the user starts again.
     */
    val isLocked: Boolean get() = hasPendingFinalization

    val canConfirm: Boolean
        get() = !saving && permission == CalendarPermissionState.Granted && selectedCalendarId != null
}

sealed interface DraftEvent {
    /** Saved. The event's detail screen opens, with "Event saved to <calendar>" over it. */
    data class Saved(val itemId: String, val calendarTitle: String) : DraftEvent

    /** The backend already had this item — nothing was created here. */
    data object AlreadySaved : DraftEvent

    /**
     * The draft expired with an event already in the calendar.
     *
     * @param eventRemoved whether that event could be deleted. False means the user has to remove it
     *   themselves, and Home says so — the flow that held its id is gone either way.
     */
    data class ExpiredWithEvent(val eventRemoved: Boolean) : DraftEvent

    /** Discarded, or there was nothing here to show. Home, quietly. */
    data object Left : DraftEvent

    /** A vocabulary analysis reached this destination; word choice comes first. */
    data object OpenChooseWord : DraftEvent

    /**
     * An onboarding sample was saved or discarded. Replaces [Saved] and [Left] for a sample, because
     * the onboarding path goes on to the share guide instead of the item or Home. Skip in the demo
     * header is not this event: it sends [Left].
     */
    data class SampleFinished(val saved: Boolean) : DraftEvent
}

/**
 * The calendar draft screen's state.
 *
 * Port of `expo/src/components/calendar-draft-card.tsx`, with the one-tap confirm approved on
 * 2026-09-13: Expo's first tap only asked for the permission and loaded the calendar list, so its
 * primary button said "Continue" and saved nothing. Here the permission is requested when the screen
 * opens, the calendar chips are on screen from the start, and the button always means what it says.
 */
@HiltViewModel
class DraftViewModel
@Inject
constructor(
    private val repository: AnalysisFlowRepository,
    private val calendars: AndroidCalendars,
    private val selectedCalendar: SelectedCalendarStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CalendarDraftUiState())
    val uiState: StateFlow<CalendarDraftUiState> = _uiState.asStateFlow()

    private val _events = Channel<DraftEvent>(capacity = Channel.BUFFERED)
    val events: Flow<DraftEvent> = _events.receiveAsFlow()

    /**
     * Stops the flow watcher from firing after the screen is already on its way out.
     *
     * A successful confirm empties the flow, which the watcher below would otherwise read as "there
     * is no draft here" and answer with a second navigation. Expo solves the same race by checking
     * the current pathname.
     */
    private var finished = false

    /** True when the discard in progress came from Skip in the demo header. */
    private var discardSkipsDemo = false

    init {
        viewModelScope.launch {
            repository.flow.collect { flow ->
                if (finished) return@collect
                when (val analysis = flow.analysis) {
                    // A successful confirm empties the flow before `finished` is set, so an empty
                    // flow mid-save is this screen's own doing, not a reason to go Home.
                    null -> if (!_uiState.value.saving) finish(DraftEvent.Left)

                    is DraftAnalysis.Vocabulary -> finish(DraftEvent.OpenChooseWord)

                    // A draft of a kind with its own review screen. This screen cannot show it.
                    // Home offers Resume, which opens the right screen.
                    is DraftAnalysis.Place,
                    is DraftAnalysis.Contact,
                    is DraftAnalysis.Task,
                    is DraftAnalysis.Reminder,
                    is DraftAnalysis.Note,
                    -> finish(DraftEvent.Left)

                    is DraftAnalysis.Calendar -> _uiState.update { state ->
                        // The edited draft wins: this collector also runs on Remna's own writes, and
                        // taking the stored copy back would undo the keystroke that caused them.
                        val draft = state.draft ?: analysis.draft
                        state.copy(
                            draft = draft,
                            errors = validateCalendarDraft(draft),
                            screenshotUri = flow.pendingScreenshot?.uri,
                            hasPendingFinalization = flow.pendingFinalization != null,
                            isSample = flow.isSample,
                        )
                    }
                }
            }
        }
        viewModelScope.launch { loadCalendars() }
    }

    /**
     * The user asked for another kind, and the switch screen is opening in place of this one.
     *
     * From here the flow changes kind under this screen. The watcher would read that as "this is
     * the wrong screen" and answer with a navigation of its own, on top of the one the switch
     * screen makes. Called before the navigation, so the latch is set before any such write.
     */
    fun onSwitchKindStarted() {
        finished = true
    }

    // --- editing ---------------------------------------------------------------------------------

    /**
     * Every field except the two that move the start. Empty text becomes null for the optional ones.
     *
     * Ignored once the form is locked. The screen already disables its fields; this is the same rule
     * stated where the state lives, so a future caller cannot edit a draft that is no longer used.
     */
    fun onDraftChange(draft: CalendarDraft) {
        if (_uiState.value.isLocked) return
        applyDraft(draft)
    }

    /**
     * The start moved, so the end follows it, holding the event's length.
     *
     * End date and time live behind the disclosure, so a start dragged past them would fail
     * validation somewhere the user cannot see. The held length is the **resolved** one, measured
     * through the draft's zone, so an event moved across a daylight-saving boundary stays as long as
     * it was rather than gaining or losing an hour on the clock.
     *
     * Only a positive length shifts anything: a draft whose end is missing or backwards has nothing
     * worth preserving, and Expo makes the same call.
     */
    fun onStartChange(startDate: String?, startTime: String?) {
        if (_uiState.value.isLocked) return
        val current = _uiState.value.draft ?: return
        val held = span(current)
        val next = current.copy(startDate = startDate, startTime = startTime)

        val zone = zoneOf(next)
        val shifted = if (held != null && held.isPositive() && zone != null) {
            shiftedEnd(next.startDate, next.startTime, held, zone)
        } else {
            null
        }

        applyDraft(
            if (shifted == null) {
                next
            } else {
                next.copy(endDate = toIsoDate(shifted.date), endTime = toClockTime(shifted.time))
            },
        )
    }

    private fun applyDraft(draft: CalendarDraft) {
        _uiState.update { state ->
            state.copy(draft = draft, errors = validateCalendarDraft(draft), showInvalidNotice = false, error = null)
        }
        // Persisted immediately so Back, Resume and a process death all return the user's own text.
        viewModelScope.launch { repository.updateCalendarDraft(draft) }
    }

    fun onToggleMore() = _uiState.update { it.copy(showMore = !it.showMore) }

    fun onToggleScreenshot() = _uiState.update { it.copy(showScreenshot = !it.showScreenshot) }

    fun onTimeZoneSheetOpen() {
        if (_uiState.value.isLocked) return
        _uiState.update { it.copy(showTimeZoneSheet = true) }
    }

    fun onTimeZoneSheetDismiss() = _uiState.update { it.copy(showTimeZoneSheet = false) }

    fun onTimeZoneChosen(zoneId: String) {
        _uiState.update { it.copy(showTimeZoneSheet = false) }
        if (_uiState.value.isLocked) return
        _uiState.value.draft?.let { draft -> applyDraft(draft.copy(timeZone = zoneId)) }
    }

    /** Locked too: the event is already in one calendar, and moving it is not what Retry does. */
    fun onCalendarChosen(calendarId: String) {
        if (_uiState.value.isLocked) return
        _uiState.update { it.copy(selectedCalendarId = calendarId, fallbackCalendarTitle = null, error = null) }
    }

    fun onErrorDismiss() = _uiState.update { it.copy(error = null) }

    // --- permission ------------------------------------------------------------------------------

    /**
     * @param canAskAgain what `shouldShowRequestPermissionRationale` says after a refusal. False
     *   means Android will not show the dialog again, so the screen has to send the user to Settings.
     */
    fun onPermissionResult(granted: Boolean, canAskAgain: Boolean) {
        _uiState.update { state ->
            state.copy(
                permission = when {
                    granted -> CalendarPermissionState.Granted
                    canAskAgain -> CalendarPermissionState.Denied
                    else -> CalendarPermissionState.Blocked
                },
            )
        }
        if (granted) viewModelScope.launch { loadCalendars() }
    }

    /** Called when the screen comes back into view — the user may have granted it in Settings. */
    fun onResumed() {
        if (_uiState.value.permission == CalendarPermissionState.Granted) return
        if (calendars.hasPermission()) viewModelScope.launch { loadCalendars() }
    }

    private suspend fun loadCalendars() {
        if (!calendars.hasPermission()) {
            _uiState.update { it.copy(permission = CalendarPermissionState.Unknown) }
            return
        }

        when (val available = calendars.writable()) {
            is AppResult.Failure -> _uiState.update {
                it.copy(permission = CalendarPermissionState.Granted, error = available.error)
            }

            is AppResult.Success -> {
                val remembered = selectedCalendar.read()
                val chosen = available.data.firstOrNull { it.id == remembered } ?: available.data.first()
                _uiState.update { state ->
                    state.copy(
                        permission = CalendarPermissionState.Granted,
                        calendars = available.data,
                        selectedCalendarId = chosen.id,
                        // Only a *remembered* id that has gone missing is worth a word. A first run
                        // has nothing to fall back from, so it says nothing.
                        fallbackCalendarTitle = chosen.title.takeIf { remembered != null && remembered != chosen.id },
                        error = null,
                    )
                }
            }
        }
    }

    // --- confirm and discard ---------------------------------------------------------------------

    fun onConfirm() {
        val state = _uiState.value
        val draft = state.draft ?: return
        if (state.saving) return

        // Validation only gates the first attempt. A retry finalizes the draft the server reserved,
        // so a form error could not stop it from going through - and blocking it would leave the
        // user with an event and no way to save it.
        if (!state.isLocked && state.errors.isNotEmpty()) {
            // Reveal the collapsed section when that is where the problem is, or the user is told to
            // fix something they cannot see.
            _uiState.update {
                it.copy(showInvalidNotice = true, showMore = it.showMore || it.errors.keys.any(::isHiddenField))
            }
            return
        }
        val calendarId = state.selectedCalendarId ?: return

        _uiState.update { it.copy(saving = true, error = null, showInvalidNotice = false) }
        viewModelScope.launch {
            // Not on a retry: the event already lives in the calendar chosen on the first attempt,
            // and remembering a different one would offer the wrong default next time.
            if (!state.isLocked) selectedCalendar.write(calendarId)
            when (val result = repository.confirmCalendar(calendarId, draft)) {
                is AppResult.Success -> when (val outcome = result.data) {
                    is ConfirmOutcome.Saved -> finish(
                        if (state.isSample) {
                            DraftEvent.SampleFinished(saved = true)
                        } else {
                            DraftEvent.Saved(outcome.itemId, calendarTitleOf(calendarId))
                        },
                    )

                    // An earlier attempt saved the sample and only its answer was lost. The demo
                    // goes on, as it does after a normal save.
                    is ConfirmOutcome.AlreadySaved -> finish(
                        if (state.isSample) DraftEvent.SampleFinished(saved = true) else DraftEvent.AlreadySaved,
                    )
                }

                is AppResult.Failure -> {
                    // The two failures that cannot be retried: the flow is already gone, so staying
                    // here would leave the user on a screen with nothing behind it.
                    when (result.error) {
                        DomainError.DraftExpiredWithEvent -> finish(DraftEvent.ExpiredWithEvent(eventRemoved = true))
                        DomainError.DraftExpiredEventLeft -> finish(DraftEvent.ExpiredWithEvent(eventRemoved = false))
                        else -> _uiState.update { it.copy(saving = false, error = result.error) }
                    }
                }
            }
        }
    }

    /**
     * A sample is discarded without asking: it is made-up content, so nothing of the user's is lost.
     * The one exception is a sample that already created its Android event. Then the dialog must say
     * that discarding deletes the event, exactly as it does for a real draft.
     */
    fun onDiscardRequest() = requestDiscard(skipsDemo = false)

    /**
     * Skip in the demo header: discard the sample and open Home, without the share guide. It asks
     * first in the same one case as [onDiscardRequest].
     */
    fun onSkipDemo() = requestDiscard(skipsDemo = true)

    private fun requestDiscard(skipsDemo: Boolean) {
        discardSkipsDemo = skipsDemo
        val state = _uiState.value
        if (state.isSample && !state.hasPendingFinalization) {
            onDiscardConfirm()
        } else {
            _uiState.update { it.copy(showDiscardDialog = true) }
        }
    }

    fun onDiscardDismiss() = _uiState.update { it.copy(showDiscardDialog = false) }

    fun onDiscardConfirm() {
        val endsDemo = _uiState.value.isSample && !discardSkipsDemo
        _uiState.update { it.copy(showDiscardDialog = false, saving = true) }
        viewModelScope.launch {
            repository.reject()
            // The reject itself is not allowed to fail the user out of leaving: it clears the flow
            // even when the cancel or the event delete did not go through.
            finish(if (endsDemo) DraftEvent.SampleFinished(saved = false) else DraftEvent.Left)
        }
    }

    private fun calendarTitleOf(calendarId: String): String =
        _uiState.value.calendars.firstOrNull { it.id == calendarId }?.title.orEmpty()

    private suspend fun finish(event: DraftEvent) {
        finished = true
        _uiState.update { it.copy(saving = false) }
        _events.send(event)
    }

    private companion object {
        /** The four fields the disclosure hides. An error in one of them has to open it. */
        fun isHiddenField(field: CalendarField): Boolean = field in setOf(
            CalendarField.EndDate,
            CalendarField.EndTime,
            CalendarField.TimeZone,
            CalendarField.Notes,
        )
    }
}

/** `MutableStateFlow.update` without pulling in the whole `kotlinx.coroutines.flow` update import at each site. */
private inline fun MutableStateFlow<CalendarDraftUiState>.update(
    transform: (CalendarDraftUiState) -> CalendarDraftUiState,
) {
    value = transform(value)
}

/** Reads better than `!isNegative() && this != ZERO` at the one call site that needs it. */
private fun kotlin.time.Duration.isPositive(): Boolean = this > kotlin.time.Duration.ZERO
