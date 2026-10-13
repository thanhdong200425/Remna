@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.data.library

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.Dispatcher
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.common.RemnaDispatcher
import com.dong.remna.core.common.map
import com.dong.remna.core.data.calendar.AndroidCalendars
import com.dong.remna.core.data.network.ConnectivityChecker
import com.dong.remna.core.data.network.RemnaApi
import com.dong.remna.core.data.network.apiCall
import com.dong.remna.core.datastore.SelectedCalendarStore
import com.dong.remna.core.domain.anki.AnkiDroid
import com.dong.remna.core.domain.calendar.calendarEvent
import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.domain.library.SavedItemsRepository
import com.dong.remna.core.domain.library.calendarEventIdOrNull
import com.dong.remna.core.domain.library.withCalendarEvent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.ExperimentalTime

/**
 * The library, cached in memory. See [SavedItemsRepository] for the contract.
 *
 * A `MutableStateFlow` is the whole cache, as `android/CLAUDE.md` requires — no Room, no disk. It
 * survives navigation because the repository is a `@Singleton`, and it dies with the process, which
 * is correct: nothing here is the user's only copy.
 */
@Singleton
class DefaultSavedItemsRepository
@Inject
constructor(
    private val api: RemnaApi,
    private val calendars: AndroidCalendars,
    private val anki: AnkiDroid,
    private val selectedCalendar: SelectedCalendarStore,
    private val mapper: SavedItemMapper,
    private val connectivity: ConnectivityChecker,
    @param:Dispatcher(RemnaDispatcher.IO) private val ioDispatcher: CoroutineDispatcher,
) : SavedItemsRepository {

    private val cache = MutableStateFlow<List<SavedItem>>(emptyList())
    override val items: StateFlow<List<SavedItem>> = cache.asStateFlow()

    /**
     * The number of [clear] calls. Guarded by [sessionLock], together with every write of a
     * loaded list to [cache].
     *
     * A [refresh] can still be waiting for its answer when the session ends. Its list belongs to
     * the user who has just left, so it must not be published after [clear]. The next user would
     * see it.
     */
    private var session = 0
    private val sessionLock = Any()

    /** One send at a time, so two taps on one word can never both add a note. */
    private val ankiLock = Mutex()

    /** The same for "Add to calendar": two taps must not write two events. */
    private val calendarLock = Mutex()

    /**
     * The mapping runs inside `apiCall` on purpose. A body the mapper cannot read then comes back
     * as a failure and leaves the cache alone, the same as a request that never answered.
     */
    override suspend fun refresh(): AppResult<Unit> = withContext(ioDispatcher) {
        val startedIn = synchronized(sessionLock) { session }
        apiCall(connectivity) { api.items().mapNotNull(mapper::toDomain) }
            .map { loaded ->
                synchronized(sessionLock) { if (session == startedIn) cache.value = loaded }
            }
    }

    override suspend fun item(id: String): AppResult<SavedItem> = withContext(ioDispatcher) {
        apiCall(connectivity) {
            mapper.toDomain(api.item(id)) ?: error("The saved item $id is of a kind this app does not know.")
        }
    }

    override suspend fun delete(item: SavedItem): AppResult<Unit> = withContext(ioDispatcher) {
        // The Android event goes first, and the order is not cosmetic: its id lives only on the
        // item about to be deleted, so removing the item and then failing here would leave the
        // event in the user's calendar with nothing able to find it again. Same rule the discard
        // sequence in DefaultAnalysisFlowRepository follows.
        val eventId = when (item) {
            is SavedItem.Event -> item.androidEventId
            else -> item.calendarEventIdOrNull
        }
        if (eventId != null) {
            val removed = calendars.deleteEvent(eventId)
            if (removed is AppResult.Failure) return@withContext removed
        }

        apiCall(connectivity) { api.deleteItem(item.id) }
            .map { cache.update { list -> list.filterNot { it.id == item.id } } }
    }

    /**
     * `NonCancellable`, because the user can press Back while a word is on its way. The note and
     * its link then still finish together, and the word does not stay half sent.
     */
    override suspend fun sendToAnki(word: SavedItem.Word, deckId: Long): AppResult<SavedItem.Word> =
        withContext(ioDispatcher + NonCancellable) {
            ankiLock.withLock {
                // Only a clear "the note is gone" sends a linked word again. When AnkiDroid cannot
                // say, the link stays: a second card would be worse than a missing one.
                val linked = word.ankiNoteId
                if (linked != null && anki.hasNote(linked) != AppResult.Success(false)) {
                    return@withLock AppResult.Success(word)
                }

                val noteId = when (val added = anki.addWord(deckId, word)) {
                    is AppResult.Success -> added.data

                    // Nothing is in Anki, so the backend hears nothing.
                    is AppResult.Failure -> return@withLock added
                }

                // If this call fails, the note exists and the word has no note id. The next send
                // finds that note in `addWord` and links it, so there is still one card.
                apiCall(connectivity) { api.linkAnkiNote(word.id, AnkiNoteLinkDto(noteId)) }.map {
                    cache.update { list ->
                        list.map { if (it is SavedItem.Word && it.id == word.id) it.copy(ankiNoteId = noteId) else it }
                    }
                    word.copy(ankiNoteId = noteId)
                }
            }
        }

    /**
     * `NonCancellable` for the reason of [sendToAnki]: Back during the write must not leave an
     * event that the backend never heard of.
     */
    override suspend fun addToCalendar(item: SavedItem): AppResult<SavedItem> =
        withContext(ioDispatcher + NonCancellable) {
            calendarLock.withLock {
                val linked = item.calendarEventIdOrNull
                if (linked != null && calendars.eventExists(linked) != AppResult.Success(false)) {
                    return@withLock AppResult.Success(item)
                }
                val event = when (item) {
                    is SavedItem.Task -> item.calendarEvent()

                    is SavedItem.Reminder -> item.calendarEvent()

                    is SavedItem.Event,
                    is SavedItem.Word,
                    is SavedItem.Place,
                    is SavedItem.Contact,
                    is SavedItem.Note,
                    -> null
                } ?: return@withLock AppResult.Failure(
                    DomainError.Unknown(IllegalStateException("This item has no calendar event.")),
                )

                val calendarId = when (val chosen = calendarToWriteInto()) {
                    is AppResult.Success -> chosen.data
                    is AppResult.Failure -> return@withLock chosen
                }
                val eventId = when (val created = calendars.createEvent(calendarId, event)) {
                    is AppResult.Success -> created.data
                    is AppResult.Failure -> return@withLock created
                }

                when (
                    val sent = apiCall(connectivity) {
                        api.linkCalendarEvent(item.id, CalendarEventLinkDto(eventId))
                    }
                ) {
                    is AppResult.Failure -> {
                        // The backend does not know this event, so nothing could find it later.
                        calendars.deleteEvent(eventId)
                        sent
                    }

                    is AppResult.Success -> {
                        val updated = item.withCalendarEvent(eventId)
                        cache.update { list -> list.map { if (it.id == item.id) updated else it } }
                        AppResult.Success(updated)
                    }
                }
            }
        }

    override suspend fun checkCalendarEvent(item: SavedItem): AppResult<SavedItem> {
        val linked = item.calendarEventIdOrNull ?: return AppResult.Success(item)
        return calendars.eventExists(linked).map { exists ->
            if (exists) item else item.withCalendarEvent(null)
        }
    }

    /** The calendar the user chose last for an event, else the first one: the primary one. */
    private suspend fun calendarToWriteInto(): AppResult<String> {
        val available = when (val result = calendars.writable()) {
            is AppResult.Success -> result.data
            is AppResult.Failure -> return result
        }
        val remembered = selectedCalendar.read()
        return AppResult.Success((available.firstOrNull { it.id == remembered } ?: available.first()).id)
    }

    override fun clear() {
        synchronized(sessionLock) {
            session++
            cache.value = emptyList()
        }
    }
}
