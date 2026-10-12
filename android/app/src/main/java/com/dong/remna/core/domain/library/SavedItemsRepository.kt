package com.dong.remna.core.domain.library

import com.dong.remna.core.common.AppResult
import kotlinx.coroutines.flow.StateFlow

/**
 * Everything the user has saved, in one list.
 *
 * `GET /items` answers every kind together, already sorted by `createdAt`. One `@Singleton` holds
 * the list, so Home and Library read the same data and a delete on a detail screen is visible on
 * both the moment the user lands back.
 *
 * Per `android/CLAUDE.md`: the repository *is* the cache. There is no Room table behind it, and
 * [items] starts empty, so every screen must tolerate an empty first frame.
 */
interface SavedItemsRepository {

    /** The list, newest first. Empty until the first [refresh] answers. */
    val items: StateFlow<List<SavedItem>>

    /**
     * Reloads the list.
     *
     * A failure leaves [items] exactly as it was: an empty library reads as items having been
     * deleted, which is worse than showing a list that is a few seconds old. An item of a kind
     * this version of the app does not know is left out.
     */
    suspend fun refresh(): AppResult<Unit>

    /**
     * One item, carrying a **fresh** [ScreenshotAccess].
     *
     * This is the only call that can produce a usable screenshot token, and every call rotates it.
     * Call it once when a detail screen opens; calling it again invalidates the token the screen is
     * already showing an image with.
     */
    suspend fun item(id: String): AppResult<SavedItem>

    /**
     * Writes a task or a reminder into the Android calendar, then tells the backend which event
     * holds it. Returns the item with its event id.
     *
     * The calendar is the one events use: the calendar the user chose last, else the primary one.
     * An item whose event still exists comes back as it is, with nothing written.
     *
     * If the backend call fails, the event that was just written is deleted again, so no event is
     * left that Remnas cannot find. A task with no due date has no event and fails.
     */
    suspend fun addToCalendar(item: SavedItem): AppResult<SavedItem>

    /**
     * The item with its calendar event id removed, when the user deleted that event in the
     * calendar app. Makes no request: the next "Add to calendar" replaces the id on the server.
     * An item with no event, or whose event still exists, comes back as it is.
     */
    suspend fun checkCalendarEvent(item: SavedItem): AppResult<SavedItem>

    /**
     * Deletes an item, and for an event, a task or a reminder the Android calendar event with it.
     *
     * **The Android event goes first.** Its id lives only on the item being deleted, so removing
     * the item and then failing would strand the event in the user's calendar with nothing able to
     * find it. If the device delete fails, nothing else happens and the failure is returned: the
     * item stays, and with it the only remaining way to reach that event.
     *
     * The server answers 204 whether or not the item was there, so this is idempotent.
     */
    suspend fun delete(item: SavedItem): AppResult<Unit>

    /**
     * Sends a word to AnkiDroid, then tells the backend which note holds it. Returns the word with
     * its note id.
     *
     * **Safe to call again after a failure.** If the backend call fails, the note is in Anki and
     * the word has no note id. The next call finds that note and links it, so there is no second
     * card. A word whose note still exists comes back as it is, with nothing sent.
     *
     * A failure in AnkiDroid sends no request: Remnas never claims a note that does not exist.
     */
    suspend fun sendToAnki(word: SavedItem.Word, deckId: Long): AppResult<SavedItem.Word>

    /**
     * Empties [items] without a request, for a session that has ended.
     *
     * The list belongs to the user who loaded it. The next user must not see it for a moment
     * before their own [refresh] answers.
     */
    fun clear()
}
