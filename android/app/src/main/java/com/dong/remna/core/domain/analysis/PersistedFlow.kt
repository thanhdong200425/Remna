package com.dong.remna.core.domain.analysis

import com.dong.remna.core.domain.calendar.CalendarDraft
import com.dong.remna.core.domain.contact.ContactDraft
import com.dong.remna.core.domain.note.NoteDraft
import com.dong.remna.core.domain.place.PlaceDraft
import com.dong.remna.core.domain.reminder.ReminderDraft
import com.dong.remna.core.domain.task.TaskDraft
import com.dong.remna.core.domain.vocabulary.VocabularyCard
import com.dong.remna.core.domain.vocabulary.VocabularyDraft
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The things a screenshot can turn into. The names are the ones the server uses. */
@Serializable
enum class AnalysisKind {
    @SerialName("calendar")
    Calendar,

    @SerialName("vocabulary")
    Vocabulary,

    @SerialName("place")
    Place,

    @SerialName("contact")
    Contact,

    @SerialName("task")
    Task,

    @SerialName("reminder")
    Reminder,

    @SerialName("note")
    Note,
}

/**
 * The onboarding samples. Remna draws one synthetic screenshot for each.
 *
 * It is declared here, not in the onboarding package, because the flow stores it
 * ([PersistedFlow.sample]). The names on disk are written by hand, so renaming a value does not
 * change a stored flow.
 */
@Serializable
enum class SampleKind {
    @SerialName("event")
    Event,

    @SerialName("word")
    Word,
}

/**
 * The image formats the backend accepts. A closed set rather than a free string, exactly as
 * `expo/src/types/analysis.ts` declares it — `persisted-flow.ts` drops a stored screenshot whose
 * type is not one of these, and so does this enum, by failing to decode.
 */
@Serializable
enum class ScreenshotMimeType(val wireValue: String) {
    @SerialName("image/png")
    Png("image/png"),

    @SerialName("image/jpeg")
    Jpeg("image/jpeg"),

    @SerialName("image/webp")
    Webp("image/webp"),
}

/**
 * A screenshot staged in app cache, waiting to be analyzed.
 *
 * [uri] points at Remna's own copy, never at the incoming `content://`: a URI grant does not
 * survive process death (`android/CLAUDE.md` → Platform integration). [idempotencyKey] is minted
 * once when the screenshot is staged and sent as the `Idempotency-Key` header, so a retry after a
 * timeout cannot produce a second analysis.
 */
@Serializable
data class PendingScreenshot(
    val uri: String,
    val name: String,
    val mimeType: ScreenshotMimeType,
    val idempotencyKey: String,
)

/**
 * A server-side draft awaiting the user's confirmation.
 *
 * Discriminated on `kind`, which is also the wire discriminator inside the analyze response's
 * `outcome: "draft"` envelope. `outcome` itself is the *response* discriminator and is decided at
 * the API boundary (M1); by the time a draft reaches this model it is already known to be a draft,
 * so it is not repeated here.
 */
@Serializable
sealed interface DraftAnalysis {
    val reused: Boolean
    val analysisId: String
    val expiresAt: String

    /**
     * The other kinds this draft can switch to with one tap: the kinds the model saw in the
     * screenshot, and the kinds the user extracted before. Empty in a flow stored by an app version
     * from before the switch existed.
     */
    val alternativeKinds: List<AnalysisKind>

    val kind: AnalysisKind

    @Serializable
    @SerialName("calendar")
    data class Calendar(
        override val reused: Boolean = false,
        override val analysisId: String,
        override val expiresAt: String,
        override val alternativeKinds: List<AnalysisKind> = emptyList(),
        val draft: CalendarDraft,
    ) : DraftAnalysis {
        override val kind: AnalysisKind get() = AnalysisKind.Calendar
    }

    @Serializable
    @SerialName("vocabulary")
    data class Vocabulary(
        override val reused: Boolean = false,
        override val analysisId: String,
        override val expiresAt: String,
        override val alternativeKinds: List<AnalysisKind> = emptyList(),
        val draft: VocabularyDraft,
    ) : DraftAnalysis {
        override val kind: AnalysisKind get() = AnalysisKind.Vocabulary
    }

    /**
     * The chosen place and the user's edits are inside [draft], as for an event. So this kind
     * needs no slot of its own in [PersistedFlow].
     */
    @Serializable
    @SerialName("place")
    data class Place(
        override val reused: Boolean = false,
        override val analysisId: String,
        override val expiresAt: String,
        override val alternativeKinds: List<AnalysisKind> = emptyList(),
        val draft: PlaceDraft,
    ) : DraftAnalysis {
        override val kind: AnalysisKind get() = AnalysisKind.Place
    }

    /** Like [Place]: the chosen contact and the user's edits are inside [draft]. */
    @Serializable
    @SerialName("contact")
    data class Contact(
        override val reused: Boolean = false,
        override val analysisId: String,
        override val expiresAt: String,
        override val alternativeKinds: List<AnalysisKind> = emptyList(),
        val draft: ContactDraft,
    ) : DraftAnalysis {
        override val kind: AnalysisKind get() = AnalysisKind.Contact
    }

    /** Like [Place]: the chosen task and the user's edits are inside [draft]. */
    @Serializable
    @SerialName("task")
    data class Task(
        override val reused: Boolean = false,
        override val analysisId: String,
        override val expiresAt: String,
        override val alternativeKinds: List<AnalysisKind> = emptyList(),
        val draft: TaskDraft,
    ) : DraftAnalysis {
        override val kind: AnalysisKind get() = AnalysisKind.Task
    }

    /** Like [Place]: the chosen reminder and the user's edits are inside [draft]. */
    @Serializable
    @SerialName("reminder")
    data class Reminder(
        override val reused: Boolean = false,
        override val analysisId: String,
        override val expiresAt: String,
        override val alternativeKinds: List<AnalysisKind> = emptyList(),
        val draft: ReminderDraft,
    ) : DraftAnalysis {
        override val kind: AnalysisKind get() = AnalysisKind.Reminder
    }

    /** Like [Place]: the user's edits are inside [draft]. A note has one card and no list. */
    @Serializable
    @SerialName("note")
    data class Note(
        override val reused: Boolean = false,
        override val analysisId: String,
        override val expiresAt: String,
        override val alternativeKinds: List<AnalysisKind> = emptyList(),
        val draft: NoteDraft,
    ) : DraftAnalysis {
        override val kind: AnalysisKind get() = AnalysisKind.Note
    }
}

/**
 * [selectedTerm] points at the candidate the user tapped and never changes; [card] is the freely
 * edited copy, so renaming the term keeps the pointer.
 */
@Serializable
data class VocabularySelection(val selectedTerm: String, val card: VocabularyCard)

/**
 * An Android calendar event Remna has already created but has not finalized server-side.
 *
 * This is the single most important thing in the store. If it is lost, the event stays in the
 * user's calendar forever with nothing in Remna pointing at it — which is why the confirm sequence
 * persists it and *awaits the write* before calling finalize (PLAN.md → "The analysis flow state
 * machine").
 */
@Serializable
data class PendingFinalization(val analysisId: String, val androidCalendarId: String, val androidEventId: String)

/**
 * Everything the in-flight analysis flow holds, and the only thing besides the selected calendar id
 * that Remna keeps on disk. Port of `PersistedFlow` in `expo/src/types/analysis.ts`.
 *
 * Two cross-field invariants hold on every value that comes out of the store, and
 * [com.dong.remna.core.datastore.normalizePersistedFlow] is what enforces them: a vocabulary flow
 * never carries [pendingFinalization], and a calendar flow never carries [vocabularySelection].
 *
 * [pendingKindSwitch] is the kind the user asked to switch the draft to. It is written before the
 * request and removed after a clear answer, so a lost answer costs nothing: Resume sends the same
 * request again, and the server answers it without a second model call. It is never set together
 * with [pendingFinalization], because a draft with an Android event behind it cannot switch.
 *
 * [draftEdited] is true once the user changed the draft. A switch throws the edits away, so the
 * screen asks first when it is true.
 *
 * [sample] is set for a flow that started from an onboarding sample screenshot. It is part of the
 * flow, not a separate setting, so it goes away when the flow is saved, discarded or replaced. A
 * flow with no screenshot is never a sample. The kind is stored, not only a flag, because the demo
 * header on Preview shows how many steps that sample has.
 */
@Serializable
data class PersistedFlow(
    val pendingScreenshot: PendingScreenshot? = null,
    val analysis: DraftAnalysis? = null,
    val vocabularySelection: VocabularySelection? = null,
    val pendingFinalization: PendingFinalization? = null,
    val pendingKindSwitch: AnalysisKind? = null,
    val draftEdited: Boolean = false,
    val sample: SampleKind? = null,
) {
    /** Not stored: it has no backing field, so the serializer does not write it. */
    val isSample: Boolean get() = sample != null
}
