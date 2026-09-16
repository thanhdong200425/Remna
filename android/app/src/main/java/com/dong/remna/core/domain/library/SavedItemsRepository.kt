package com.dong.remna.core.domain.library

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.domain.analysis.AnalysisKind
import kotlinx.coroutines.flow.StateFlow

/**
 * Everything the user has saved, in one list.
 *
 * The backend has no combined route, so this merges `GET /calendar-items` and
 * `GET /vocabulary-items` and sorts them by `createdAt`. Expo refetches both on every screen focus
 * and keeps nothing (`expo/src/hooks/use-saved-items.ts`); here one `@Singleton` holds the list, so
 * Home and Library read the same data and a delete on a detail screen is visible on both the moment
 * the user lands back.
 *
 * Per `android/CLAUDE.md`: the repository *is* the cache. There is no Room table behind it, and
 * [items] starts empty, so every screen must tolerate an empty first frame.
 */
interface SavedItemsRepository {

    /** The merged list, newest first. Empty until the first [refresh] lands. */
    val items: StateFlow<List<SavedItem>>

    /**
     * Reloads both lists.
     *
     * A failure on either side leaves [items] exactly as it was: half a library reads as items
     * having been deleted, which is worse than showing a list that is a few seconds old.
     */
    suspend fun refresh(): AppResult<Unit>

    /**
     * One item, carrying a **fresh** [ScreenshotAccess].
     *
     * This is the only call that can produce a usable screenshot token, and every call rotates it.
     * Call it once when a detail screen opens; calling it again invalidates the token the screen is
     * already showing an image with.
     */
    suspend fun item(kind: AnalysisKind, id: String): AppResult<SavedItem>

    /**
     * Deletes an item, and for an event the Android calendar event with it.
     *
     * **The Android event goes first.** Its id lives only on the item being deleted, so removing
     * the item and then failing would strand the event in the user's calendar with nothing able to
     * find it. If the device delete fails, nothing else happens and the failure is returned: the
     * item stays, and with it the only remaining way to reach that event.
     *
     * The server answers 204 whether or not the item was there, so this is idempotent.
     */
    suspend fun delete(item: SavedItem): AppResult<Unit>
}
