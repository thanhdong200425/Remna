@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.common

import com.dong.remna.core.domain.library.SavedItem
import kotlin.time.ExperimentalTime

/**
 * One list for both actions, newest saved first. Port of `expo/src/lib/saved-items.ts`.
 *
 * The backend already returns each list sorted by `createdAt` descending, but they arrive as two
 * lists and the user thinks in one. Sorting again across both is what interleaves them.
 */
fun mergeSavedItems(events: List<SavedItem.Event>, words: List<SavedItem.Word>): List<SavedItem> =
    (events + words).sortedByDescending { it.createdAt }
