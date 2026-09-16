package com.dong.remna.core.domain.vocabulary

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The editable card. [term] and [definition] are required to save; everything else is optional and
 * stays nullable. Direct port of `VocabularyCard` in `expo/src/types/vocabulary.ts`.
 */
@Serializable
data class VocabularyCard(
    val term: String,
    val definition: String,
    val partOfSpeech: String? = null,
    val pronunciation: String? = null,
    val example: String? = null,
)

/**
 * One editable field on the card, used as the key of a validation error map. Port of
 * `VocabularyField` in `expo/src/types/vocabulary.ts`.
 */
enum class VocabularyField {
    Term,
    Definition,
    PartOfSpeech,
    Pronunciation,
    Example,
}

/** Where a candidate came from. */
@Serializable
enum class CandidateOrigin {
    @SerialName("detected")
    Detected,

    @SerialName("typed")
    Typed,
}

/**
 * A candidate word, already carrying a complete card. [surfaceForm] is the form as it appears in
 * `sourceSentence`, which is what makes inline highlighting possible; [card]`.term` is its
 * dictionary headword.
 *
 * Deviation from the Expo type, which spreads `VocabularyCard`'s five fields onto the candidate
 * itself: Kotlin has no structural spread, and flattening would mean either duplicating the five
 * fields or making `VocabularyCandidate` extend a data class, which Kotlin forbids. Holding the
 * card by composition keeps one definition of "a card". The wire shape is unaffected because
 * nothing decodes a candidate yet — the DTO that does (M4) maps the flat JSON onto this.
 */
@Serializable
data class VocabularyCandidate(val card: VocabularyCard, val surfaceForm: String, val origin: CandidateOrigin)

/**
 * The vocabulary draft. The server caps detected candidates at 4 and stores at most 8.
 * [selectedTerm] is null until the user picks a word.
 */
@Serializable
data class VocabularyDraft(
    val sourceSentence: String? = null,
    val candidates: List<VocabularyCandidate> = emptyList(),
    val selectedTerm: String? = null,
)
