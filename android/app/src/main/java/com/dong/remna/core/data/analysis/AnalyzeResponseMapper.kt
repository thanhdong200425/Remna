package com.dong.remna.core.data.analysis

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.analysis.AnalyzeOutcome
import com.dong.remna.core.domain.analysis.DraftAnalysis
import com.dong.remna.core.domain.calendar.CalendarDraft
import com.dong.remna.core.domain.vocabulary.VocabularyCandidate
import com.dong.remna.core.domain.vocabulary.VocabularyCard
import com.dong.remna.core.domain.vocabulary.VocabularyDraft
import kotlinx.serialization.json.Json

private const val OUTCOME_DRAFT = "draft"
private const val OUTCOME_EXISTING_ITEM = "existing_item"
private const val KIND_CALENDAR = "calendar"
private const val KIND_VOCABULARY = "vocabulary"

/**
 * [AnalyzeResponseDto] to the domain, or a failure describing what the body was missing.
 *
 * A 2xx whose body does not carry what the caller needs is a real case, not a paranoid one: the
 * envelope is assembled by hand in `analysis.service.ts`, and a draft with no `analysisId` is
 * unusable even though it parsed. That is what `AppResult.flatMap` exists for — the network layer
 * is content, the caller is not.
 */
fun AnalyzeResponseDto.toAnalyzeOutcome(json: Json): AppResult<AnalyzeOutcome> = when (outcome) {
    OUTCOME_DRAFT -> toDraft(json)
    OUTCOME_EXISTING_ITEM -> toExistingItem()
    else -> malformed("Unknown analyze outcome '$outcome'.")
}

private fun AnalyzeResponseDto.toDraft(json: Json): AppResult<AnalyzeOutcome> {
    val id = analysisId ?: return malformed("A draft response carried no analysisId.")
    val expiry = expiresAt ?: return malformed("A draft response carried no expiresAt.")
    val body = draft ?: return malformed("A draft response carried no draft.")

    val analysis = runCatching {
        when (kind) {
            KIND_CALENDAR -> DraftAnalysis.Calendar(
                reused = reused,
                analysisId = id,
                expiresAt = expiry,
                draft = json.decodeFromJsonElement(CalendarDraft.serializer(), body),
            )

            KIND_VOCABULARY -> DraftAnalysis.Vocabulary(
                reused = reused,
                analysisId = id,
                expiresAt = expiry,
                draft = json.decodeFromJsonElement(VocabularyDraftDto.serializer(), body).toDomain(),
            )

            else -> return malformed("Unknown analysis kind '$kind'.")
        }
    }.getOrElse { return malformed("A $kind draft did not match the expected shape.") }

    return AppResult.Success(AnalyzeOutcome.Draft(analysis))
}

private fun AnalyzeResponseDto.toExistingItem(): AppResult<AnalyzeOutcome> {
    val id = item?.id ?: return malformed("An existing_item response carried no item id.")
    val analysisKind = when (kind) {
        KIND_CALENDAR -> AnalysisKind.Calendar
        KIND_VOCABULARY -> AnalysisKind.Vocabulary
        else -> return malformed("Unknown analysis kind '$kind'.")
    }
    return AppResult.Success(AnalyzeOutcome.ExistingItem(kind = analysisKind, itemId = id))
}

fun VocabularyDraftDto.toDomain(): VocabularyDraft = VocabularyDraft(
    sourceSentence = sourceSentence,
    candidates = candidates.map { it.toDomain() },
    selectedTerm = selectedTerm,
)

fun VocabularyCandidateDto.toDomain(): VocabularyCandidate = VocabularyCandidate(
    card = VocabularyCard(
        term = term,
        definition = definition,
        partOfSpeech = partOfSpeech,
        pronunciation = pronunciation,
        example = example,
    ),
    surfaceForm = surfaceForm,
    origin = origin,
)

/**
 * A malformed body is [DomainError.Unknown], not [DomainError.Api]: `Api` means the server
 * described its own failure, and this is the opposite — a success the client could not use. The
 * message is for the log, never for the screen.
 */
private fun malformed(message: String): AppResult<Nothing> =
    AppResult.Failure(DomainError.Unknown(IllegalStateException(message)))
