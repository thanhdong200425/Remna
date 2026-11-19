package com.dong.remna.core.data.analysis

import com.dong.remna.core.domain.vocabulary.CandidateOrigin
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * The analyze response, flattened.
 *
 * `POST /analyses` answers one of four shapes, discriminated by **two** fields: `outcome` says
 * draft or saved item, and `kind` says calendar or vocabulary. kotlinx.serialization can key a
 * sealed hierarchy on one custom discriminator, not on two, and the second one changes the type of
 * a *sibling* field rather than of the envelope — so this is decoded flat and branched by hand in
 * [toAnalyzeOutcome]. A hand-written branch over four cases is smaller than the custom serializer
 * that would be needed to express it, and it fails loudly on a shape the backend never sends.
 *
 * [draft] stays a [JsonObject] for the same reason: which draft it is depends on [kind].
 */
@Serializable
data class AnalyzeResponseDto(
    val outcome: String,
    val kind: String,
    val reused: Boolean = false,
    val analysisId: String? = null,
    val expiresAt: String? = null,
    val draft: JsonObject? = null,
    val item: SavedItemRefDto? = null,
    /** Only on a draft. Kind names, as the server spells them. */
    val alternativeKinds: List<String> = emptyList(),
)

/**
 * Only the id is read from a saved item. See [com.dong.remna.core.domain.analysis.AnalyzeOutcome]
 * for why the rest of the body is deliberately dropped.
 */
@Serializable
data class SavedItemRefDto(val id: String)

/**
 * The vocabulary draft as the wire carries it: candidates are **flat**, with the five card fields
 * sitting beside `surfaceForm` and `origin` (`vocabulary.schemas.ts` → `storedCandidateSchema`).
 *
 * The domain model composes a `VocabularyCard` instead, so this DTO exists to do that one
 * reshaping. The calendar draft needs no DTO: `CalendarDraft` already is the wire shape,
 * field for field, and duplicating eleven fields to prove it would only give the two copies a
 * chance to drift.
 */
@Serializable
data class VocabularyDraftDto(
    val sourceSentence: String? = null,
    val candidates: List<VocabularyCandidateDto> = emptyList(),
    val selectedTerm: String? = null,
)

@Serializable
data class VocabularyCandidateDto(
    val term: String,
    val surfaceForm: String,
    val definition: String,
    val partOfSpeech: String? = null,
    val pronunciation: String? = null,
    val example: String? = null,
    val origin: CandidateOrigin = CandidateOrigin.Detected,
)

/**
 * The body of `POST /analyses/{id}/kind`.
 *
 * [context] travels again because a switch to the calendar kind reads the screenshot afresh, and
 * "tomorrow at 9" only means something next to the device's time and zone.
 */
@Serializable
data class SwitchKindDto(val kind: String, val context: AnalysisContextDto)

/**
 * The `context` part every analyze request carries, as `analysis.schemas.ts` requires it:
 * an ISO-8601 instant, an IANA zone, a BCP-47 locale, and the app language.
 *
 * [language] is `"en"` or `"vi"`, always sent. A server without the field drops it, and a server
 * with it reads a missing key as `"en"`, so an older app still works.
 *
 * [sample] is true for an onboarding sample, which costs no scan. The server cannot know a sample
 * from its bytes, because the app draws the samples at run time. The field is in the JSON only
 * when it is true: the app's `Json` does not write a default value, and `true` is not the
 * default. `AnalysisContextDtoTest` checks both cases.
 */
@Serializable
data class AnalysisContextDto(
    @SerialName("now") val now: String,
    @SerialName("timeZone") val timeZone: String,
    @SerialName("locale") val locale: String,
    @SerialName("language") val language: String,
    @SerialName("sample") val sample: Boolean = false,
)
