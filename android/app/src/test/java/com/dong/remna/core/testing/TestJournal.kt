package com.dong.remna.core.testing

/**
 * One ordered list of what the fakes were asked to do, across fakes.
 *
 * Some of M2's rules are about **order**, not about results: the pending Android event has to be
 * deleted before the server draft is cancelled, because the event id lives inside the flow that
 * cancel starts tearing down. Per-fake call lists cannot express that — each one only knows its own
 * half. Passing the same journal to both fakes puts the two halves on one timeline.
 */
class TestJournal {
    private val entries = mutableListOf<String>()

    fun record(entry: String) {
        entries += entry
    }

    fun all(): List<String> = entries.toList()

    /** True when [first] was recorded before [second], and both were recorded at all. */
    fun happenedInOrder(first: String, second: String): Boolean {
        val firstAt = entries.indexOf(first)
        val secondAt = entries.indexOf(second)
        return firstAt >= 0 && secondAt >= 0 && firstAt < secondAt
    }
}
