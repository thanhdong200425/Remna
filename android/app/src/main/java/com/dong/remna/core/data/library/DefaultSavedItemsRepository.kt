package com.dong.remna.core.data.library

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.Dispatcher
import com.dong.remna.core.common.RemnaDispatcher
import com.dong.remna.core.common.map
import com.dong.remna.core.data.calendar.AndroidCalendars
import com.dong.remna.core.data.network.ConnectivityChecker
import com.dong.remna.core.data.network.RemnaApi
import com.dong.remna.core.data.network.apiCall
import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.domain.library.SavedItemsRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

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
        if (item is SavedItem.Event) {
            val removed = calendars.deleteEvent(item.androidEventId)
            if (removed is AppResult.Failure) return@withContext removed
        }

        apiCall(connectivity) { api.deleteItem(item.id) }
            .map { cache.update { list -> list.filterNot { it.id == item.id } } }
    }

    override fun clear() {
        synchronized(sessionLock) {
            session++
            cache.value = emptyList()
        }
    }
}
