@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.domain.handoff

import com.dong.remna.core.testing.SavedItemFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.time.ExperimentalTime

class HandOffTest {

    /** The id is the one Android gave the event when Remnas created it. */
    @Test
    fun `an event opens its Android event id`() {
        val event = SavedItemFixtures.event("e1")

        assertEquals(HandOff.CalendarEvent(eventId = "event-e1"), event.handOff())
    }

    /** A word goes to AnkiDroid with its own code, which needs a deck and a permission. */
    @Test
    fun `a word has no hand-off`() {
        assertNull(SavedItemFixtures.word("w1").handOff())
    }
}
