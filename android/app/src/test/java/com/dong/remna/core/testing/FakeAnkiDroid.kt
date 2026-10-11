package com.dong.remna.core.testing

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.domain.anki.AnkiAvailability
import com.dong.remna.core.domain.anki.AnkiDeck
import com.dong.remna.core.domain.anki.AnkiDroid
import com.dong.remna.core.domain.anki.AnkiPreferences
import com.dong.remna.core.domain.library.SavedItem
import kotlinx.coroutines.CompletableDeferred

/** AnkiDroid, scripted. Ready by default, with two decks, and every word becomes note 1001. */
class FakeAnkiDroid(private val journal: TestJournal? = null) : AnkiDroid {

    var state = AnkiAvailability.Ready
    var decksResult: AppResult<List<AnkiDeck>> = AppResult.Success(listOf(DEFAULT, ENGLISH))
    var addResult: AppResult<String> = AppResult.Success(NOTE_ID)
    var hasNoteResult: AppResult<Boolean> = AppResult.Success(true)

    val addedWords = mutableListOf<Pair<Long, SavedItem.Word>>()
    val checkedNoteIds = mutableListOf<String>()
    var deckCalls = 0

    override fun availability(): AnkiAvailability = state

    override suspend fun decks(): AppResult<List<AnkiDeck>> {
        deckCalls++
        return decksResult
    }

    override suspend fun addWord(deckId: Long, word: SavedItem.Word): AppResult<String> {
        journal?.record("addWord")
        addedWords += deckId to word
        return addResult
    }

    override suspend fun hasNote(noteId: String): AppResult<Boolean> {
        checkedNoteIds += noteId
        return hasNoteResult
    }

    companion object {
        val DEFAULT = AnkiDeck(id = 1, name = "Default")
        val ENGLISH = AnkiDeck(id = 2, name = "English")
        const val NOTE_ID = "1001"
    }
}

/** [AnkiPreferences] in memory. Nothing is remembered at first, as on a new phone. */
class FakeAnkiPreferences : AnkiPreferences {

    var deck: AnkiDeck? = null
    var saveToAnki = false
    var noteTypeId: Long? = null

    /**
     * Holds a read between its two halves, as a real DataStore read can be held: the value is
     * taken when the read starts, and it comes back only when the gate opens.
     */
    var readGate: CompletableDeferred<Unit>? = null

    override suspend fun deck(): AnkiDeck? {
        val read = deck
        readGate?.await()
        return read
    }

    override suspend fun setDeck(deck: AnkiDeck?): AppResult<Unit> {
        this.deck = deck
        return AppResult.Success(Unit)
    }

    override suspend fun saveToAnki(): Boolean = saveToAnki

    override suspend fun setSaveToAnki(on: Boolean): AppResult<Unit> {
        saveToAnki = on
        return AppResult.Success(Unit)
    }

    override suspend fun noteTypeId(): Long? = noteTypeId

    override suspend fun setNoteTypeId(id: Long): AppResult<Unit> {
        noteTypeId = id
        return AppResult.Success(Unit)
    }
}
