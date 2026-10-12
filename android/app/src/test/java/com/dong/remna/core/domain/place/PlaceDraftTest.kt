package com.dong.remna.core.domain.place

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PlaceDraftTest {

    private val lumen = PlaceCard(name = "Cafe Lumen", address = "12 Hang Bac, Hanoi", note = "Egg coffee")
    private val giang = PlaceCard(name = "Giang Cafe")
    private val draft = PlaceDraft(candidates = listOf(lumen, giang))

    /** The server sends no `selected`. The main place is the first one. */
    @Test
    fun `the first candidate is selected at first`() {
        assertEquals(0, draft.selected)
        assertEquals(lumen, draft.card)
    }

    @Test
    fun `selecting a candidate shows it`() {
        assertEquals(giang, draft.select(1).card)
    }

    /** A stored index can be wrong after the list changed. The screen must still have a place. */
    @Test
    fun `an index outside the list gives the first candidate`() {
        assertEquals(lumen, draft.copy(selected = 7).card)
        assertEquals(giang, draft.select(7).card)
        assertEquals(lumen, draft.select(-1).card)
    }

    @Test
    fun `an edit replaces only the selected candidate`() {
        val edited = draft.select(1).withCard(giang.copy(address = "39 Nguyen Huu Huan"))

        assertEquals(listOf(lumen, giang.copy(address = "39 Nguyen Huu Huan")), edited.candidates)
        assertEquals(1, edited.selected)
    }

    /** The user edits the first place, looks at the second one, and comes back. */
    @Test
    fun `each candidate keeps its own edits`() {
        val edited = draft.withCard(lumen.copy(note = "Go early")).select(1).select(0)

        assertEquals("Go early", edited.card.note)
    }

    @Test
    fun `a draft with no candidate cannot be built`() {
        assertThrows(IllegalArgumentException::class.java) { PlaceDraft(candidates = emptyList()) }
    }
}
