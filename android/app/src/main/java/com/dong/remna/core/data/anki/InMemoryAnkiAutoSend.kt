package com.dong.remna.core.data.anki

import com.dong.remna.core.domain.anki.AnkiAutoSend
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [AnkiAutoSend] in memory. One mark is enough: the user saves one word at a time, and the screen
 * of that word opens right after.
 *
 * The ids are compared with `==`, which for a `String` compares the text. An `AtomicReference`
 * would compare the two objects, and the id the review screen marks is never the same object as
 * the id of the item the word screen loads.
 */
@Singleton
class InMemoryAnkiAutoSend
@Inject
constructor() : AnkiAutoSend {
    private val lock = Any()
    private var marked: String? = null

    override fun mark(itemId: String) = synchronized(lock) { marked = itemId }

    override fun take(itemId: String): Boolean = synchronized(lock) {
        if (marked != itemId) return@synchronized false
        marked = null
        true
    }
}
