package com.dong.remna.feature.library.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.data.calendar.AndroidCalendars
import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.domain.library.SavedItemsRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The calendar permission, as far as "Add to calendar" on a task or a reminder got with it. */
enum class CalendarAccess {
    /** Not asked, or granted. Nothing to show. */
    Fine,

    /** Refused, and Android can ask again. */
    Denied,

    /** Refused for good. Only the system settings can turn it on. */
    Blocked,
}

data class SavedItemDetailUiState(
    val item: SavedItem? = null,
    val loading: Boolean = true,
    val showScreenshot: Boolean = false,
    val busy: Boolean = false,
    val error: DomainError? = null,
    val calendarAccess: CalendarAccess = CalendarAccess.Fine,
    /**
     * Why "Add to calendar" failed. Apart from [error], because the scaffold reads a calendar
     * failure in [error] as a failed delete of the event.
     */
    val calendarError: DomainError? = null,
) {
    /** Only a single-item read carries a token, so this is the only way an image can be shown. */
    val canShowScreenshot: Boolean get() = item?.screenshot != null
}

/** The one thing a detail screen tells its host: the item is gone, go back. */
data object SavedItemDeleted

/**
 * Both detail screens. They differ in what they draw, not in what they do, so one ViewModel serves
 * both. One route reads an item of any kind, so the ViewModel needs only the id.
 *
 * **The item is loaded once** and kept. It is tempting to reload whenever the screen resumes, the
 * way Home and Library do, but a saved item is not a list: every single-item read mints a new
 * screenshot access token and kills the previous one, so a reload while the image is on screen
 * would make it answer 403. [reload] exists for the Retry button, where there is no image to lose.
 *
 * The id arrives through an assisted factory rather than a `SavedStateHandle`, because a
 * Navigation 3 entry hands its key to the composable directly and nothing writes nav arguments into
 * saved state.
 */
@HiltViewModel(assistedFactory = SavedItemDetailViewModel.Factory::class)
class SavedItemDetailViewModel
@AssistedInject
constructor(
    private val repository: SavedItemsRepository,
    private val calendars: AndroidCalendars,
    @Assisted private val itemId: String,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(itemId: String): SavedItemDetailViewModel
    }

    private val _uiState = MutableStateFlow(SavedItemDetailUiState())
    val uiState: StateFlow<SavedItemDetailUiState> = _uiState.asStateFlow()

    private val _events = Channel<SavedItemDeleted>(Channel.BUFFERED)
    val events: Flow<SavedItemDeleted> = _events.receiveAsFlow()

    init {
        reload()
    }

    fun reload() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            when (val result = repository.item(itemId)) {
                is AppResult.Success ->
                    _uiState.update { it.copy(item = result.data, loading = false) }

                is AppResult.Failure ->
                    _uiState.update { it.copy(loading = false, error = result.error) }
            }
        }
    }

    fun toggleScreenshot() = _uiState.update { it.copy(showScreenshot = !it.showScreenshot) }

    /**
     * The screen tried to open the other app for this item. [opened] is false when no app on the
     * phone took it. The screen starts the app itself, because only an Activity can do that inside
     * the task of Remnas; this ViewModel only keeps what the user must read.
     */
    fun onHandOffResult(opened: Boolean) =
        _uiState.update { it.copy(error = if (opened) null else DomainError.NoAppForHandOff) }

    /**
     * "Add to calendar" on a task or a reminder. Returns false when the calendar permission is
     * missing: the screen then asks for it, and [onCalendarPermissionResult] goes on from there.
     */
    fun addToCalendar(): Boolean {
        if (!calendars.hasPermission()) return false
        val item = _uiState.value.item ?: return true
        viewModelScope.launch {
            _uiState.update {
                it.copy(busy = true, error = null, calendarError = null, calendarAccess = CalendarAccess.Fine)
            }
            when (val result = repository.addToCalendar(item)) {
                is AppResult.Success -> _uiState.update { it.copy(item = result.data, busy = false) }
                is AppResult.Failure -> _uiState.update { it.copy(busy = false, calendarError = result.error) }
            }
        }
        return true
    }

    /** @param canAskAgain what `shouldShowRequestPermissionRationale` says after a refusal. */
    fun onCalendarPermissionResult(granted: Boolean, canAskAgain: Boolean) {
        if (granted) {
            addToCalendar()
            return
        }
        _uiState.update {
            it.copy(calendarAccess = if (canAskAgain) CalendarAccess.Denied else CalendarAccess.Blocked)
        }
    }

    /**
     * The user may have deleted the event in the calendar app while Remnas was in the background.
     * Then "Add to calendar" comes back. A failure here changes nothing: the button stays as it is.
     */
    fun checkCalendarEvent() {
        val item = _uiState.value.item ?: return
        if (_uiState.value.busy) return
        viewModelScope.launch {
            val checked = repository.checkCalendarEvent(item)
            if (checked is AppResult.Success && checked.data != item) {
                _uiState.update { state -> if (state.item == item) state.copy(item = checked.data) else state }
            }
        }
    }

    fun delete() {
        val item = _uiState.value.item ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            when (val result = repository.delete(item)) {
                // The row is already out of the repository's cache, so Home and Library are correct
                // the moment the user lands back on them.
                is AppResult.Success -> _events.send(SavedItemDeleted)

                is AppResult.Failure ->
                    _uiState.update { it.copy(busy = false, error = result.error) }
            }
        }
    }
}
