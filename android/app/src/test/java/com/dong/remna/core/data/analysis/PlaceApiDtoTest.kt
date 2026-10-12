package com.dong.remna.core.data.analysis

import com.dong.remna.core.domain.place.PlaceCard
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The same check [VocabularyApiDtoTest] has for the card of a word: the server needs every key,
 * also one with null. The Json is built like the one of
 * [com.dong.remna.core.data.network.NetworkModule].
 */
class PlaceApiDtoTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    @Test
    fun `nulls are written, no key is dropped`() {
        val body = json.encodeToString(PlaceBodyDto.serializer(), PlaceCard(address = "12 Hang Bac").toBody())

        assertEquals("""{"name":null,"address":"12 Hang Bac","note":null}""", body)
    }

    /** The server trims. Two places that trim could disagree about what was sent. */
    @Test
    fun `the values reach the wire as the user typed them`() {
        val body = PlaceCard(name = " Cafe Lumen ", note = " ").toBody()

        assertEquals(PlaceBodyDto(name = " Cafe Lumen ", address = null, note = " "), body)
    }
}
