package com.dong.remna.core.data.library

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.Dispatcher
import com.dong.remna.core.common.RemnaDispatcher
import com.dong.remna.core.common.map
import com.dong.remna.core.common.mergeSavedItems
import com.dong.remna.core.data.calendar.AndroidCalendars
import com.dong.remna.core.data.network.ConnectivityChecker
import com.dong.remna.core.data.network.RemnaApi
import com.dong.remna.core.data.network.apiCall
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.domain.library.SavedItemsRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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

    override suspend fun refresh(): AppResult<Unit> = withContext(ioDispatcher) {
        val (events, words) = coroutineScope {
            val eventsCall = async { apiCall(connectivity) { api.calendarItems() } }
            val wordsCall = async { apiCall(connectivity) { api.vocabularyItems() } }
            eventsCall.await() to wordsCall.await()
        }

        // Either failure leaves the cache alone. Half a library reads as items having been deleted,
        // which is a worse lie than a list that is a few seconds old.
        if (events is AppResult.Failure) return@withContext events
        if (words is AppResult.Failure) return@withContext words

        cache.value = mergeSavedItems(
            events = (events as AppResult.Success).data.map { mapper.toDomain(it.item) },
            words = (words as AppResult.Success).data.map { mapper.toDomain(it.item) },
        )
        AppResult.Success(Unit)
    }

    override suspend fun item(kind: AnalysisKind, id: String): AppResult<SavedItem> = withContext(ioDispatcher) {
        when (kind) {
            AnalysisKind.Calendar ->
                apiCall(connectivity) { api.calendarItem(id) }.map { mapper.toDomain(it.item) }

            AnalysisKind.Vocabulary ->
                apiCall(connectivity) { api.vocabularyItem(id) }.map { mapper.toDomain(it.item) }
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

        val deleted = when (item) {
            is SavedItem.Event -> apiCall(connectivity) { api.deleteCalendarItem(item.id) }
            is SavedItem.Word -> apiCall(connectivity) { api.deleteVocabularyItem(item.id) }
        }

        deleted.map { cache.update { list -> list.filterNot { it.id == item.id } } }
    }
}
