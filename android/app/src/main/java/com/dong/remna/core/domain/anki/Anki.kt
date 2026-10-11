package com.dong.remna.core.domain.anki

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.domain.library.SavedItem

/**
 * The runtime permission AnkiDroid defines for its API.
 *
 * It is here and not in `data`, because the screen that asks for it must name it and a screen never
 * imports the data layer. Remnas only uses the permission. AnkiDroid owns it.
 */
const val ANKI_PERMISSION = "com.ichi2.anki.permission.READ_WRITE_DATABASE"

/** What Remnas can do with AnkiDroid at this moment. Read it again on every resume: it can change. */
enum class AnkiAvailability {
    /** AnkiDroid is not on this phone. */
    NotInstalled,

    /**
     * AnkiDroid is installed, but its setting "Enable AnkiDroid API" is off. Android then shows no
     * AnkiDroid provider, the same as with no AnkiDroid at all. An install button would be wrong
     * here, which is why this is its own state.
     */
    ApiOff,

    /** AnkiDroid is ready, and the user has not given Remnas [ANKI_PERMISSION] yet. */
    PermissionNeeded,

    Ready,
}

/** One deck in AnkiDroid. [id] means nothing on another phone, unless both sync one collection. */
data class AnkiDeck(val id: Long, val name: String)

/**
 * The AnkiDroid app on this phone.
 *
 * Every method except [availability] needs [AnkiAvailability.Ready] and answers
 * [com.dong.remna.core.common.DomainError.AnkiUnavailable] without it.
 */
interface AnkiDroid {

    /** Cheap, and never cached: Android can take the permission away while the app is closed. */
    fun availability(): AnkiAvailability

    /**
     * The decks a new card can go to, sorted by name. Filtered decks are left out: AnkiDroid
     * refuses a new card in one.
     */
    suspend fun decks(): AppResult<List<AnkiDeck>>

    /**
     * Returns the id of the "Remnas" note that holds this word.
     *
     * **Adds a note only when none exists.** A second call for the same word finds the first note
     * and returns its id, so a send that stopped half way can be repeated with no second card.
     *
     * [com.dong.remna.core.common.DomainError.AnkiDeckMissing] when [deckId] is no longer a deck.
     */
    suspend fun addWord(deckId: Long, word: SavedItem.Word): AppResult<String>

    /** False when the user deleted the note in Anki. A failure means "not known", not "gone". */
    suspend fun hasNote(noteId: String): AppResult<Boolean>
}

/**
 * What Remnas remembers about Anki on this phone.
 *
 * A device preference, not account data: a deck id and a note type id mean nothing on another
 * phone. Sign-out keeps them, like the chosen calendar.
 */
interface AnkiPreferences {

    /** The deck the user picked, or null before the first pick. */
    suspend fun deck(): AnkiDeck?

    /** Null forgets the deck, for a deck that is no longer in AnkiDroid. */
    suspend fun setDeck(deck: AnkiDeck?): AppResult<Unit>

    /** The "Also save to Anki" switch of the word review screen. Off until the user turns it on. */
    suspend fun saveToAnki(): Boolean

    suspend fun setSaveToAnki(on: Boolean): AppResult<Unit>

    /** The "Remnas" note type Remnas created or found in AnkiDroid. It still works after a rename. */
    suspend fun noteTypeId(): Long?

    suspend fun setNoteTypeId(id: Long): AppResult<Unit>
}

/**
 * Says that the word saved a moment ago goes to Anki when its own screen opens.
 *
 * In memory only, and that is on purpose. The mark connects two screens that follow each other in
 * one second. If Android stops the app in between, the mark is gone, the word is still saved, and
 * its screen shows "Send to Anki". Nothing is lost, and nothing is sent without the user seeing it.
 */
interface AnkiAutoSend {

    fun mark(itemId: String)

    /** True one time for a marked item. The mark is removed, so a second screen sends nothing. */
    fun take(itemId: String): Boolean
}
