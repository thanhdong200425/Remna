package com.dong.remna.core.data.analysis

import com.dong.remna.core.domain.note.NoteDraft
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The same check [PlaceApiDtoTest] has for a place: the server needs every key, also one with null
 * and a list with nothing in it. The Json is built like the one of
 * [com.dong.remna.core.data.network.NetworkModule].
 */
class NoteApiDtoTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    @Test
    fun `nulls and an empty list are written, no key is dropped`() {
        val body = json.encodeToString(NoteBodyDto.serializer(), NoteDraft(text = "Wi-Fi: lumen2026").toBody())

        assertEquals("""{"title":null,"text":"Wi-Fi: lumen2026","links":[]}""", body)
    }

    /**
     * The server trims, drops an empty row and adds `https://`. An empty row is sent, so the
     * server names a wrong row by the number it has on the screen.
     */
    @Test
    fun `the values reach the wire as the user typed them`() {
        val body = NoteDraft(title = " Oats ", text = " ", links = listOf("", "example.com/a")).toBody()

        assertEquals(NoteBodyDto(title = " Oats ", text = " ", links = listOf("", "example.com/a")), body)
    }

    /** The draft of the server has the shape of [NoteDraft]. */
    @Test
    fun `a draft of the server is decoded as it is`() {
        val draft = json.decodeFromString(
            NoteDraft.serializer(),
            """{"title":"Overnight oats","text":"½ cup oats\n½ cup milk","links":["https://example.com/overnight-oats"]}""",
        )

        assertEquals(
            NoteDraft(
                title = "Overnight oats",
                text = "½ cup oats\n½ cup milk",
                links = listOf("https://example.com/overnight-oats"),
            ),
            draft,
        )
    }
}
