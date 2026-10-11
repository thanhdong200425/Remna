@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.testing

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.domain.library.SavedItemsRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.ExperimentalTime

/**
 * The library, scripted.
 *
 * [refresh] publishes [refreshed] on success and leaves the list alone on failure, because that is
 * the rule the real repository follows and every screen above it is written against.
 */
class FakeSavedItemsRepository : SavedItemsRepository {

    private val cache = MutableStateFlow<List<SavedItem>>(emptyList())
    override val items: StateFlow<List<SavedItem>> = cache.asStateFlow()

    /** What the next [refresh] publishes. */
    var refreshed: List<SavedItem> = emptyList()
    var refreshFailure: DomainError? = null

    var itemResult: AppResult<SavedItem>? = null
    var deleteFailure: DomainError? = null

    var refreshCalls = 0
    val readItemIds = mutableListOf<String>()
    val deletedItems = mutableListOf<SavedItem>()

    override suspend fun refresh(): AppResult<Unit> {
        refreshCalls++
        refreshFailure?.let { return AppResult.Failure(it) }
        cache.value = refreshed
        return AppResult.Success(Unit)
    }

    override suspend fun item(id: String): AppResult<SavedItem> {
        readItemIds += id
        return itemResult ?: AppResult.Failure(
            DomainError.Api(status = 404, code = "ITEM_NOT_FOUND", message = "Not found."),
        )
    }

    override suspend fun delete(item: SavedItem): AppResult<Unit> {
        deletedItems += item
        deleteFailure?.let { return AppResult.Failure(it) }
        cache.update { list -> list.filterNot { it.id == item.id } }
        return AppResult.Success(Unit)
    }

    /**
     * Null: the word comes back with [FakeAnkiDroid.NOTE_ID], as after a send that worked. The
     * gate holds the answer back, for the state between the tap and the answer.
     */
    var sendResult: AppResult<SavedItem.Word>? = null
    var sendGate: CompletableDeferred<Unit>? = null
    val sentWords = mutableListOf<Pair<SavedItem.Word, Long>>()

    override suspend fun sendToAnki(word: SavedItem.Word, deckId: Long): AppResult<SavedItem.Word> {
        sentWords += word to deckId
        sendGate?.await()
        return sendResult ?: AppResult.Success(word.copy(ankiNoteId = FakeAnkiDroid.NOTE_ID))
    }

    var clearCalls = 0

    override fun clear() {
        clearCalls++
        cache.value = emptyList()
    }
}
