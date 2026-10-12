package com.dong.remna.core.common

import com.dong.remna.core.domain.place.PlaceCard
import com.dong.remna.core.domain.place.PlaceField
import org.junit.Assert.assertEquals
import org.junit.Test

/** The same rules as `place-draft.service.ts` on the server. */
class PlaceCardValidationTest {

    @Test
    fun `a place with only a name is valid`() {
        assertEquals(emptyMap<PlaceField, String>(), validatePlaceCard(PlaceCard(name = "Cafe Lumen")))
    }

    /** "Meet me at 12 Hang Bac" in a chat. */
    @Test
    fun `a place with only an address is valid`() {
        assertEquals(emptyMap<PlaceField, String>(), validatePlaceCard(PlaceCard(address = "12 Hang Bac")))
    }

    @Test
    fun `a place with no name and no address is told to add one`() {
        assertEquals(
            mapOf(PlaceField.Name to "Add a name or an address."),
            validatePlaceCard(PlaceCard(note = "Egg coffee")),
        )
    }

    /** The server trims before it checks, so spaces are no name. */
    @Test
    fun `a blank name and a blank address do not count`() {
        assertEquals(
            mapOf(PlaceField.Name to "Add a name or an address."),
            validatePlaceCard(PlaceCard(name = "  ", address = "")),
        )
    }

    @Test
    fun `a value over the limit of the server is refused`() {
        val errors = validatePlaceCard(
            PlaceCard(name = "x".repeat(201), address = "x".repeat(501), note = "x".repeat(1_001)),
        )

        assertEquals(
            mapOf(
                PlaceField.Name to "Keep this under 200 characters.",
                PlaceField.Address to "Keep this under 500 characters.",
                PlaceField.Note to "Keep this under 1000 characters.",
            ),
            errors,
        )
    }

    @Test
    fun `a value at the limit is valid`() {
        val card = PlaceCard(name = "x".repeat(200), address = "x".repeat(500), note = "x".repeat(1_000))

        assertEquals(emptyMap<PlaceField, String>(), validatePlaceCard(card))
    }
}
