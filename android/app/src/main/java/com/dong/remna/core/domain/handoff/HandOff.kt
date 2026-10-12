package com.dong.remna.core.domain.handoff

import com.dong.remna.core.domain.library.SavedItem

/**
 * What another app gets from a saved item: plain values, and no Android class.
 *
 * A screen asks an item for its hand-off and gives it to the launcher in `core/ui/handoff`, which
 * turns it into an Intent. The values are here so that a JVM test can check them, and so that the
 * launcher is the same code for every kind.
 *
 * A word is not here. It goes to AnkiDroid through a content provider, and it needs a deck and a
 * permission first, so it has its own code in `core/domain/anki`.
 */
sealed interface HandOff {
    /** One event in the calendar app of the phone. */
    data class CalendarEvent(val eventId: String) : HandOff
}

/** The hand-off of this item, or null for a kind that has none. */
fun SavedItem.handOff(): HandOff? = when (this) {
    is SavedItem.Event -> HandOff.CalendarEvent(androidEventId)
    is SavedItem.Word -> null
}
