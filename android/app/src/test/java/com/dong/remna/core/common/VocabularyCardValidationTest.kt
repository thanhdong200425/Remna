package com.dong.remna.core.common

import com.dong.remna.core.domain.vocabulary.VocabularyCard
import com.dong.remna.core.domain.vocabulary.VocabularyField
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Port of `expo/src/lib/__tests__/vocabulary-card-validation-test.ts`. */
class VocabularyCardValidationTest {

    @Test
    fun `accepts a complete card and one with only the required fields`() {
        val complete = VocabularyCard(
            term = "ubiquitous",
            definition = "Present everywhere.",
            partOfSpeech = "adjective",
            pronunciation = "/juːˈbɪkwɪtəs/",
            example = "Screens are ubiquitous now.",
        )

        assertEquals(emptyMap<VocabularyField, String>(), validateVocabularyCard(complete))
        assertEquals(
            emptyMap<VocabularyField, String>(),
            validateVocabularyCard(
                complete.copy(partOfSpeech = null, pronunciation = null, example = null),
            ),
        )
    }

    /** Whitespace counts as missing: the server trims before it checks, and so does this. */
    @Test
    fun `requires a term and a definition`() {
        val errors = validateVocabularyCard(VocabularyCard(term = "  ", definition = ""))

        assertEquals(
            mapOf(
                VocabularyField.Term to "Term is required.",
                VocabularyField.Definition to "Definition is required.",
            ),
            errors,
        )
    }

    @Test
    fun `enforces the length limits on every field`() {
        val errors = validateVocabularyCard(
            VocabularyCard(
                term = "a".repeat(201),
                definition = "b".repeat(1_001),
                partOfSpeech = "c".repeat(51),
                pronunciation = "d".repeat(101),
                example = "e".repeat(1_001),
            ),
        )

        mapOf(
            VocabularyField.Term to "200",
            VocabularyField.Definition to "1000",
            VocabularyField.PartOfSpeech to "50",
            VocabularyField.Pronunciation to "100",
            VocabularyField.Example to "1000",
        ).forEach { (field, limit) ->
            val message = errors[field]
            assertTrue("$field said: $message", message != null && message.contains(limit))
        }
    }
}
