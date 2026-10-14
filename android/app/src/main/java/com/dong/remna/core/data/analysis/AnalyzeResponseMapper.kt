package com.dong.remna.core.data.analysis

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.common.map
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.analysis.AnalyzeOutcome
import com.dong.remna.core.domain.analysis.DraftAnalysis
import com.dong.remna.core.domain.calendar.CalendarDraft
import com.dong.remna.core.domain.contact.ContactDraft
import com.dong.remna.core.domain.note.NoteDraft
import com.dong.remna.core.domain.place.PlaceDraft
import com.dong.remna.core.domain.reminder.ReminderDraft
import com.dong.remna.core.domain.task.TaskDraft
import com.dong.remna.core.domain.vocabulary.VocabularyCandidate
import com.dong.remna.core.domain.vocabulary.VocabularyCard
import com.dong.remna.core.domain.vocabulary.VocabularyDraft
import kotlinx.serialization.json.Json

private const val OUTCOME_DRAFT = "draft"
private const val OUTCOME_EXISTING_ITEM = "existing_item"
private const val KIND_CALENDAR = "calendar"
private const val KIND_VOCABULARY = "vocabulary"
private const val KIND_PLACE = "place"
private const val KIND_CONTACT = "contact"
private const val KIND_TASK = "task"
private const val KIND_REMINDER = "reminder"
private const val KIND_NOTE = "note"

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

/**
 * The answer of `POST /analyses/{id}/kind`: the analyze envelope, but only ever a draft. A saved
 * item here would mean the analysis was confirmed, and the server refuses a switch for that.
 */
fun AnalyzeResponseDto.toDraftAnalysis(json: Json): AppResult<DraftAnalysis> = when (outcome) {
    OUTCOME_DRAFT -> toDraft(json).map { it.analysis }
    else -> malformed("A kind switch answered '$outcome' instead of a draft.")
}

/** The name the server uses for a kind, for a request body. */
fun AnalysisKind.wireName(): String = when (this) {
    AnalysisKind.Calendar -> KIND_CALENDAR
    AnalysisKind.Vocabulary -> KIND_VOCABULARY
    AnalysisKind.Place -> KIND_PLACE
    AnalysisKind.Contact -> KIND_CONTACT
    AnalysisKind.Task -> KIND_TASK
    AnalysisKind.Reminder -> KIND_REMINDER
    AnalysisKind.Note -> KIND_NOTE
}

private fun String.toAnalysisKind(): AnalysisKind? = when (this) {
    KIND_CALENDAR -> AnalysisKind.Calendar
    KIND_VOCABULARY -> AnalysisKind.Vocabulary
    KIND_PLACE -> AnalysisKind.Place
    KIND_CONTACT -> AnalysisKind.Contact
    KIND_TASK -> AnalysisKind.Task
    KIND_REMINDER -> AnalysisKind.Reminder
    KIND_NOTE -> AnalysisKind.Note
    else -> null
}

private fun AnalyzeResponseDto.toDraft(json: Json): AppResult<AnalyzeOutcome.Draft> {
    val id = analysisId ?: return malformed("A draft response carried no analysisId.")
    val expiry = expiresAt ?: return malformed("A draft response carried no expiresAt.")
    val body = draft ?: return malformed("A draft response carried no draft.")
    // A kind this app version does not have is left out, not an error: a newer backend can name
    // kinds an older app cannot draw, and the draft itself is still perfectly usable.
    val alternatives = alternativeKinds.mapNotNull { it.toAnalysisKind() }

    val analysis = runCatching {
        when (kind) {
            KIND_CALENDAR -> DraftAnalysis.Calendar(
                reused = reused,
                analysisId = id,
                expiresAt = expiry,
                alternativeKinds = alternatives,
                draft = json.decodeFromJsonElement(CalendarDraft.serializer(), body),
            )

            KIND_VOCABULARY -> DraftAnalysis.Vocabulary(
                reused = reused,
                analysisId = id,
                expiresAt = expiry,
                alternativeKinds = alternatives,
                draft = json.decodeFromJsonElement(VocabularyDraftDto.serializer(), body).toDomain(),
            )

            // The wire shape is the shape of the domain type, so it is decoded directly. A draft
            // with no place fails in the constructor and is caught below, like any other shape
            // that does not match.
            KIND_PLACE -> DraftAnalysis.Place(
                reused = reused,
                analysisId = id,
                expiresAt = expiry,
                alternativeKinds = alternatives,
                draft = json.decodeFromJsonElement(PlaceDraft.serializer(), body),
            )

            KIND_CONTACT -> DraftAnalysis.Contact(
                reused = reused,
                analysisId = id,
                expiresAt = expiry,
                alternativeKinds = alternatives,
                draft = json.decodeFromJsonElement(ContactDraft.serializer(), body),
            )

            // Like a place: the wire shape, with its time zone, is the shape of the domain type.
            KIND_TASK -> DraftAnalysis.Task(
                reused = reused,
                analysisId = id,
                expiresAt = expiry,
                alternativeKinds = alternatives,
                draft = json.decodeFromJsonElement(TaskDraft.serializer(), body),
            )

            KIND_REMINDER -> DraftAnalysis.Reminder(
                reused = reused,
                analysisId = id,
                expiresAt = expiry,
                alternativeKinds = alternatives,
                draft = json.decodeFromJsonElement(ReminderDraft.serializer(), body),
            )

            // One note and no list of candidates: `{ title, text, links }`.
            KIND_NOTE -> DraftAnalysis.Note(
                reused = reused,
                analysisId = id,
                expiresAt = expiry,
                alternativeKinds = alternatives,
                draft = json.decodeFromJsonElement(NoteDraft.serializer(), body),
            )

            else -> return malformed("Unknown analysis kind '$kind'.")
        }
    }.getOrElse { return malformed("A $kind draft did not match the expected shape.") }

    return AppResult.Success(AnalyzeOutcome.Draft(analysis))
}

private fun AnalyzeResponseDto.toExistingItem(): AppResult<AnalyzeOutcome> {
    val id = item?.id ?: return malformed("An existing_item response carried no item id.")
    val analysisKind = kind.toAnalysisKind() ?: return malformed("Unknown analysis kind '$kind'.")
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
