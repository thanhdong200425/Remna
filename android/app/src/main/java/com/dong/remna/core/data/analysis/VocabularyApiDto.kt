package com.dong.remna.core.data.analysis

import com.dong.remna.core.domain.vocabulary.VocabularyCard
import kotlinx.serialization.Serializable

/**
 * The wire shapes for word selection and the vocabulary finalize. `vocabulary.schemas.ts` is the
 * contract.
 *
 * **The request bodies carry no defaults**, for the reason written out in [ReservationDraftDto]:
 * `vocabularyItemInputSchema` declares every key `.nullable()` rather than `.optional()`, so a
 * missing key is a 422 and not a default.
 *
 * In the selection body, [SelectTermDto.language] is the app language, `"en"` or `"vi"`. The AI
 * writes the definition in it.
 */
@Serializable
data class SelectTermDto(val term: String, val language: String)

/** The reviewed card, which is the whole finalize body. `sourceSentence` is not sent: the server
 * copies it from the draft it stored. */
@Serializable
data class VocabularyCardDto(
    val term: String,
    val definition: String,
    val partOfSpeech: String?,
    val pronunciation: String?,
    val example: String?,
)

/**
 * What `POST /analyses/{id}/selection` answers.
 *
 * Its own envelope, not the analyze one: there is no `outcome` and no `expiresAt`. The draft comes
 * back whole, with the typed word appended as a candidate and `selectedTerm` set.
 */
@Serializable
data class SelectionResponseDto(
    val analysisId: String? = null,
    val kind: String? = null,
    val draft: VocabularyDraftDto,
)

fun VocabularyCard.toDto(): VocabularyCardDto = VocabularyCardDto(
    term = term,
    definition = definition,
    partOfSpeech = partOfSpeech,
    pronunciation = pronunciation,
    example = example,
)
