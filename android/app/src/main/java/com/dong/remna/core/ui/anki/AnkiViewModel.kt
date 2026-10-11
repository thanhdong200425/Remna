@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.ui.anki

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.anki.AnkiAutoSend
import com.dong.remna.core.domain.anki.AnkiAvailability
import com.dong.remna.core.domain.anki.AnkiDeck
import com.dong.remna.core.domain.anki.AnkiDroid
import com.dong.remna.core.domain.anki.AnkiPreferences
import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.domain.library.SavedItemsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import kotlin.time.ExperimentalTime

/** Where one word is on its way to Anki. */
enum class AnkiSend { Idle, Sending, Sent }

/** How the user answered the permission dialog, when the answer was not "allow". */
enum class AnkiRefusal {
    /** Refused once. Android shows the dialog again on the next request. */
    Refused,

    /** Android no longer shows the dialog. Only the system settings can turn the permission on. */
    Blocked,
}

/**
 * The Anki state of one screen: the switch row of the word review screen, or the "Send to Anki"
 * action of a saved word.
 *
 * @param saveToAnki the remembered value of the switch. The switch shows [switchOn], which is
 *   stricter: a remembered "on" that can no longer work shows as off.
 * @param decks not null while the deck sheet is open.
 */
data class AnkiUiState(
    val availability: AnkiAvailability = AnkiAvailability.NotInstalled,
    val refusal: AnkiRefusal? = null,
    val saveToAnki: Boolean = false,
    val deck: AnkiDeck? = null,
    val decks: List<AnkiDeck>? = null,
    val showInstallDialog: Boolean = false,
    val send: AnkiSend = AnkiSend.Idle,
    val error: DomainError? = null,
) {
    /**
     * The review screen draws its row only when AnkiDroid can take a card, with or without the
     * permission. A user with no AnkiDroid sees no Anki text there; the word screen explains it.
     */
    val optionVisible: Boolean
        get() = availability == AnkiAvailability.Ready || availability == AnkiAvailability.PermissionNeeded

    val switchOn: Boolean
        get() = saveToAnki && availability == AnkiAvailability.Ready && deck != null
}

sealed interface AnkiEvent {
    /** Show the system dialog for the AnkiDroid permission. The answer comes back to the ViewModel. */
    data object RequestPermission : AnkiEvent
}

/**
 * One ViewModel for both Anki screens, because both need the same two steps before anything can
 * happen: the permission, then a deck. The review screen then stores "on"; the word screen sends.
 *
 * The user's intent is kept in [pending] while those steps run. Each step that finishes calls
 * [proceed], which either asks for the next missing thing or does what the user wanted.
 */
@HiltViewModel
class AnkiViewModel
@Inject
constructor(
    private val anki: AnkiDroid,
    private val preferences: AnkiPreferences,
    private val autoSend: AnkiAutoSend,
    private val repository: SavedItemsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AnkiUiState())
    val uiState: StateFlow<AnkiUiState> = _uiState.asStateFlow()

    private val _events = Channel<AnkiEvent>(capacity = Channel.BUFFERED)
    val events: Flow<AnkiEvent> = _events.receiveAsFlow()

    private enum class Pending { TurnOn, Send }

    private var pending: Pending? = null

    /** The word of the word screen. Null on the review screen, where nothing is saved yet. */
    private var word: SavedItem.Word? = null

    /**
     * One at a time: a read of the preferences into the state, or a write of one with its state.
     *
     * Without it a resume can read "off", then the user's "on" is written and shown, and then the
     * resume puts its old "off" back on screen. That exact order happens when the permission dialog
     * closes: the screen resumes at the same moment the answer arrives.
     */
    private val preferenceLock = Mutex()

    init {
        refresh()
    }

    /**
     * Reads the state again. Never keep "ready" from an earlier moment: the user can remove
     * AnkiDroid, and Android can take the permission away while the app is in the background.
     */
    fun onResumed() {
        refresh()
        // The user can come back from AnkiDroid, where they deleted the card of this word.
        if (_uiState.value.send == AnkiSend.Sent) checkNoteStillExists()
    }

    private fun refresh() {
        viewModelScope.launch {
            preferenceLock.withLock {
                val saveToAnki = preferences.saveToAnki()
                val deck = preferences.deck()
                val availability = anki.availability()
                _uiState.update { state ->
                    state.copy(
                        availability = availability,
                        saveToAnki = saveToAnki,
                        deck = deck,
                        // The refusal text has done its job once the permission is there.
                        refusal = state.refusal.takeIf { availability == AnkiAvailability.PermissionNeeded },
                    )
                }
            }
        }
    }

    // --- the review screen ------------------------------------------------------------------

    fun onSwitchChange(on: Boolean) {
        _uiState.update { it.copy(error = null) }
        if (on) {
            pending = Pending.TurnOn
            proceed()
        } else {
            pending = null
            viewModelScope.launch { storeSaveToAnki(false) }
        }
    }

    /**
     * The word was saved. If the switch is on, mark it, so the word screen that opens next sends it.
     * The review screen calls this before it navigates.
     */
    fun onWordSaved(itemId: String) {
        if (_uiState.value.switchOn) autoSend.mark(itemId)
    }

    // --- the word screen --------------------------------------------------------------------

    /** The word screen has its word. Safe to call again with the same word: only the first call acts. */
    fun onWordLoaded(loaded: SavedItem.Word) {
        if (word?.id == loaded.id) return
        word = loaded

        if (loaded.ankiNoteId != null) {
            _uiState.update { it.copy(send = AnkiSend.Sent) }
            checkNoteStillExists()
            return
        }

        if (!autoSend.take(loaded.id)) return
        viewModelScope.launch {
            // The mark was written a moment ago with the switch on, so both are normally there. If
            // not, nothing opens by itself: the button is on screen for the user to tap.
            val deck = preferences.deck()
            if (deck != null && anki.availability() == AnkiAvailability.Ready) send(loaded, deck)
        }
    }

    /**
     * The user can have deleted the note in Anki. Only a clear "it is gone" brings the button back.
     * When AnkiDroid cannot say, the word stays "In Anki".
     */
    private fun checkNoteStillExists() {
        val current = word ?: return
        val noteId = current.ankiNoteId ?: return
        viewModelScope.launch {
            if (anki.hasNote(noteId) == AppResult.Success(false) && word?.ankiNoteId == noteId) {
                word = current.copy(ankiNoteId = null)
                _uiState.update { it.copy(send = AnkiSend.Idle) }
            }
        }
    }

    fun onSendClick() {
        if (_uiState.value.send != AnkiSend.Idle) return
        _uiState.update { it.copy(error = null) }
        pending = Pending.Send
        proceed()
    }

    fun onInstallDismiss() = _uiState.update { it.copy(showInstallDialog = false) }

    // --- the two steps both screens share ---------------------------------------------------

    fun onPermissionResult(granted: Boolean, canAskAgain: Boolean) {
        val availability = anki.availability()
        if (granted && availability == AnkiAvailability.Ready) {
            _uiState.update { it.copy(availability = availability, refusal = null) }
            proceed()
        } else {
            pending = null
            _uiState.update {
                it.copy(
                    availability = availability,
                    refusal = if (canAskAgain) AnkiRefusal.Refused else AnkiRefusal.Blocked,
                )
            }
        }
    }

    /** "Change" next to the deck name. Opens the list with nothing pending: it only changes the deck. */
    fun onDeckClick() {
        _uiState.update { it.copy(error = null) }
        openDecks()
    }

    fun onDeckPicked(deck: AnkiDeck) {
        viewModelScope.launch {
            storeDeck(deck)
            _uiState.update { it.copy(decks = null, error = null) }
            proceed()
        }
    }

    /** Closing the list with no choice ends what was pending. The switch stays off; nothing is sent. */
    fun onDeckSheetDismiss() {
        pending = null
        _uiState.update { it.copy(decks = null) }
    }

    /** Asks for the next thing that is missing, or does what the user wanted. */
    private fun proceed() {
        val wanted = pending ?: return
        val availability = anki.availability()
        _uiState.update { it.copy(availability = availability) }

        when (availability) {
            AnkiAvailability.NotInstalled -> {
                pending = null
                _uiState.update { it.copy(showInstallDialog = wanted == Pending.Send) }
            }

            // The screen shows the "API is off" text for this state. Nothing else can be done here.
            AnkiAvailability.ApiOff -> pending = null

            // Asked only in this state. With no AnkiDroid, Android refuses with no dialog, and that
            // would read as "blocked".
            AnkiAvailability.PermissionNeeded -> _events.trySend(AnkiEvent.RequestPermission)

            AnkiAvailability.Ready -> {
                val deck = _uiState.value.deck
                if (deck == null) openDecks() else finish(wanted, deck)
            }
        }
    }

    private fun finish(wanted: Pending, deck: AnkiDeck) {
        pending = null
        when (wanted) {
            Pending.TurnOn -> viewModelScope.launch { storeSaveToAnki(true) }
            Pending.Send -> word?.let { current -> viewModelScope.launch { send(current, deck) } }
        }
    }

    private fun openDecks() {
        viewModelScope.launch {
            when (val result = anki.decks()) {
                is AppResult.Success -> _uiState.update { it.copy(decks = result.data) }

                is AppResult.Failure -> {
                    pending = null
                    _uiState.update { it.copy(error = result.error, availability = anki.availability()) }
                }
            }
        }
    }

    private suspend fun storeSaveToAnki(on: Boolean) = preferenceLock.withLock {
        preferences.setSaveToAnki(on)
        _uiState.update { it.copy(saveToAnki = on) }
    }

    private suspend fun storeDeck(deck: AnkiDeck?) = preferenceLock.withLock {
        preferences.setDeck(deck)
        _uiState.update { it.copy(deck = deck) }
    }

    private suspend fun send(current: SavedItem.Word, deck: AnkiDeck) {
        if (_uiState.value.send == AnkiSend.Sending) return
        _uiState.update { it.copy(send = AnkiSend.Sending, error = null) }

        when (val result = repository.sendToAnki(current, deck.id)) {
            is AppResult.Success -> {
                word = result.data
                _uiState.update { it.copy(send = AnkiSend.Sent) }
            }

            is AppResult.Failure -> {
                _uiState.update {
                    it.copy(send = AnkiSend.Idle, error = result.error, availability = anki.availability())
                }
                if (result.error == DomainError.AnkiDeckMissing) {
                    // The remembered deck is gone, so it must not be offered again. The list opens
                    // at once, and the send continues with the deck the user picks.
                    storeDeck(null)
                    pending = Pending.Send
                    openDecks()
                }
            }
        }
    }
}
