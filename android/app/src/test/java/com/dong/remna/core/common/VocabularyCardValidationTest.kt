package com.dong.remna.core.common

import com.dong.remna.core.domain.vocabulary.VocabularyCard
import com.dong.remna.core.domain.vocabulary.VocabularyField
import org.junit.Assert.assertEquals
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

        assertEquals(emptyMap<VocabularyField, FieldMessage>(), validateVocabularyCard(complete))
        assertEquals(
            emptyMap<VocabularyField, FieldMessage>(),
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
                VocabularyField.Term to FieldMessage.Key.TermRequired,
                VocabularyField.Definition to FieldMessage.Key.DefinitionRequired,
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

        assertEquals(
            mapOf(
                VocabularyField.Term to FieldMessage.TooLong(200),
                VocabularyField.Definition to FieldMessage.TooLong(1_000),
                VocabularyField.PartOfSpeech to FieldMessage.TooLong(50),
                VocabularyField.Pronunciation to FieldMessage.TooLong(100),
                VocabularyField.Example to FieldMessage.TooLong(1_000),
            ),
            errors,
        )
    }
}
