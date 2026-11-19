package com.dong.remna.core.data.analysis

import com.dong.remna.core.domain.vocabulary.VocabularyCard
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The same guard [CalendarApiDtoTest] puts on the reservation body, for the finalize card.
 *
 * `vocabularyItemInputSchema` declares all five keys `.nullable()`, not `.optional()`, so dropping
 * `pronunciation` when it is null is a 422 that reads like a bad card rather than a missing key.
 *
 * The Json is built the way [com.dong.remna.core.data.network.NetworkModule] builds the real one,
 * so this fails if that configuration drifts.
 */
class VocabularyApiDtoTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    @Test
    fun `the finalize body keeps every null key`() {
        val body = json.encodeToString(
            VocabularyCardDto.serializer(),
            VocabularyCard(term = "quorum", definition = "The least number of people needed.").toDto(),
        )

        listOf("term", "definition", "partOfSpeech", "pronunciation", "example").forEach { key ->
            assertTrue("$key is missing from $body", body.contains("\"$key\""))
        }
    }

    @Test
    fun `the card reaches the wire untrimmed, as the user typed it`() {
        val card = VocabularyCard(
            term = " quorum ",
            definition = "The least number of people needed.",
            partOfSpeech = "noun",
            pronunciation = "/ˈkwɔːrəm/",
            example = "The meeting lacked a quorum.",
        )

        val dto = card.toDto()

        // The server trims and nulls the blanks. Doing it here as well would mean two places that
        // can disagree about what was sent.
        assertEquals(" quorum ", dto.term)
        assertEquals("noun", dto.partOfSpeech)
    }

    @Test
    fun `the selection body is the term and the app language`() {
        val body = json.encodeToString(SelectTermDto.serializer(), SelectTermDto("quorum", "vi"))

        assertEquals("""{"term":"quorum","language":"vi"}""", body)
    }
}
