package com.dong.remna.core.common

import com.dong.remna.core.domain.vocabulary.VocabularyCard
import com.dong.remna.core.domain.vocabulary.VocabularyField

/**
 * Port of `expo/src/lib/vocabulary-card-validation.ts`.
 *
 * Every message is the shipped one, word for word. They live in Kotlin rather than `strings.xml`
 * for the same reason `CalendarDraftValidation.kt`'s do: the server sends its own `fieldErrors` for
 * the same fields, so the two sets of wording have to be read side by side.
 *
 * The lengths are `vocabulary.schemas.ts`'s. They are measured **untrimmed**, exactly as Expo
 * measures them — tightening that here would reject a card the server accepts.
 */
fun validateVocabularyCard(card: VocabularyCard): Map<VocabularyField, String> {
    val errors = mutableMapOf<VocabularyField, String>()

    // Required first, then length: a blank term reports that it is missing, not that it is long.
    when {
        card.term.isBlank() -> errors[VocabularyField.Term] = TERM_REQUIRED
        else -> tooLong(card.term, VocabularyField.Term)?.let { errors[VocabularyField.Term] = it }
    }

    when {
        card.definition.isBlank() -> errors[VocabularyField.Definition] = DEFINITION_REQUIRED

        else ->
            tooLong(card.definition, VocabularyField.Definition)
                ?.let { errors[VocabularyField.Definition] = it }
    }

    tooLong(card.partOfSpeech, VocabularyField.PartOfSpeech)
        ?.let { errors[VocabularyField.PartOfSpeech] = it }
    tooLong(card.pronunciation, VocabularyField.Pronunciation)
        ?.let { errors[VocabularyField.Pronunciation] = it }
    tooLong(card.example, VocabularyField.Example)?.let { errors[VocabularyField.Example] = it }

    return errors
}

internal const val TERM_REQUIRED = "Term is required."
internal const val DEFINITION_REQUIRED = "Definition is required."

internal val VOCABULARY_LIMITS = mapOf(
    VocabularyField.Term to 200,
    VocabularyField.Definition to 1_000,
    VocabularyField.PartOfSpeech to 50,
    VocabularyField.Pronunciation to 100,
    VocabularyField.Example to 1_000,
)

private fun tooLong(value: String?, field: VocabularyField): String? {
    val limit = VOCABULARY_LIMITS.getValue(field)
    // The raw number, with no thousands separator: that is the shipped string.
    return if (value != null && value.length > limit) "Keep this under $limit characters." else null
}
