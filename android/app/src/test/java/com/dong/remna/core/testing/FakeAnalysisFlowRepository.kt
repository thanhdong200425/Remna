package com.dong.remna.core.testing

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.analysis.AnalysisFlowRepository
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.analysis.AnalyzeOutcome
import com.dong.remna.core.domain.analysis.DraftAnalysis
import com.dong.remna.core.domain.analysis.PersistedFlow
import com.dong.remna.core.domain.analysis.ScreenshotSource
import com.dong.remna.core.domain.analysis.VocabularySelection
import com.dong.remna.core.domain.analysis.isScanLimitReached
import com.dong.remna.core.domain.calendar.CalendarDraft
import com.dong.remna.core.domain.calendar.ConfirmOutcome
import com.dong.remna.core.domain.calendar.PruneResult
import com.dong.remna.core.domain.contact.ContactCard
import com.dong.remna.core.domain.contact.ContactDraft
import com.dong.remna.core.domain.note.NoteDraft
import com.dong.remna.core.domain.place.PlaceCard
import com.dong.remna.core.domain.place.PlaceDraft
import com.dong.remna.core.domain.reminder.ReminderCard
import com.dong.remna.core.domain.reminder.ReminderDraft
import com.dong.remna.core.domain.task.TaskCard
import com.dong.remna.core.domain.task.TaskDraft
import com.dong.remna.core.domain.vocabulary.VocabularyCandidate
import com.dong.remna.core.domain.vocabulary.VocabularyCard
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * The flow, without a disk or a network under it.
 *
 * The state machine itself is covered by `DefaultAnalysisFlowRepositoryTest` against a real
 * DataStore; what this fake is for is the layer above — which screen a ViewModel goes to, and what
 * it puts on screen when a call fails.
 */
class FakeAnalysisFlowRepository(initial: PersistedFlow = PersistedFlow()) : AnalysisFlowRepository {

    override val flow = MutableStateFlow(initial)

    var setPendingScreenshotResult: AppResult<Unit> = AppResult.Success(Unit)
    var analyzeResult: AppResult<AnalyzeOutcome> = AppResult.Success(
        AnalyzeOutcome.ExistingItem(
            kind = com.dong.remna.core.domain.analysis.AnalysisKind.Calendar,
            itemId = "cal_1",
        ),
    )
    var rejectResult: AppResult<Unit> = AppResult.Success(Unit)
    var confirmCalendarResult: AppResult<ConfirmOutcome> = AppResult.Success(ConfirmOutcome.Saved("item-1"))
    var pruneResult: AppResult<PruneResult> = AppResult.Success(PruneResult.Nothing)

    val staged = mutableListOf<ScreenshotSource>()
    var analyzeCalls = 0
    var rejectCalls = 0
    var pruneCalls = 0

    /** Every confirm, as the screen asked for it: the calendar chosen and the draft as edited. */
    val confirmedCalendars = mutableListOf<Pair<String, CalendarDraft>>()

    /** Every draft the screen persisted, newest last. */
    val persistedDrafts = mutableListOf<CalendarDraft>()

    var submitTermResult: AppResult<Boolean> = AppResult.Success(true)
    var confirmVocabularyResult: AppResult<String> = AppResult.Success("word-1")

    /** Every candidate tapped, every card persisted, and every term typed, newest last. */
    val selectedCandidates = mutableListOf<VocabularyCandidate>()
    val persistedCards = mutableListOf<VocabularyCard>()
    val submittedTerms = mutableListOf<String>()
    val confirmedCards = mutableListOf<VocabularyCard>()

    override suspend fun setPendingScreenshot(source: ScreenshotSource): AppResult<Unit> {
        staged += source
        return setPendingScreenshotResult
    }

    override suspend fun analyze(): AppResult<AnalyzeOutcome> {
        analyzeCalls++
        return analyzeResult
    }

    override suspend fun reject(): AppResult<Unit> {
        rejectCalls++
        return rejectResult
    }

    var discardLocalCalls = 0

    override suspend fun discardLocal(): AppResult<Unit> {
        discardLocalCalls++
        flow.value = PersistedFlow()
        return AppResult.Success(Unit)
    }

    override suspend fun updateCalendarDraft(draft: CalendarDraft): AppResult<Unit> {
        persistedDrafts += draft
        return AppResult.Success(Unit)
    }

    /** Every kind a screen asked to switch to, newest last. */
    val requestedKinds = mutableListOf<AnalysisKind>()
    var requestKindSwitchResult: AppResult<Unit> = AppResult.Success(Unit)

    /** What [switchKind] answers. Null fails the call, as an unscripted request should. */
    var switchKindResult: AppResult<DraftAnalysis>? = null
    var switchKindCalls = 0

    /** Writes the kind into [flow], because the switch screen reads it back out of there. */
    override suspend fun requestKindSwitch(kind: AnalysisKind): AppResult<Unit> {
        requestedKinds += kind
        if (requestKindSwitchResult is AppResult.Success) flow.value = flow.value.copy(pendingKindSwitch = kind)
        return requestKindSwitchResult
    }

    override suspend fun switchKind(): AppResult<DraftAnalysis> {
        switchKindCalls++
        val result = switchKindResult
            ?: AppResult.Failure(DomainError.Unknown(IllegalStateException("No switch result was scripted.")))
        if (result is AppResult.Success) {
            flow.value = flow.value.copy(analysis = result.data, vocabularySelection = null, pendingKindSwitch = null)
        }
        // Like the real repository: a blocked switch is not pending any more.
        if (result is AppResult.Failure && result.error.isScanLimitReached) {
            flow.value = flow.value.copy(pendingKindSwitch = null)
        }
        return result
    }

    override suspend fun confirmCalendar(calendarId: String, draft: CalendarDraft): AppResult<ConfirmOutcome> {
        confirmedCalendars += calendarId to draft
        return confirmCalendarResult
    }

    override suspend fun selectCandidate(candidate: VocabularyCandidate): AppResult<Unit> {
        selectedCandidates += candidate
        flow.value = flow.value.withSelection(
            VocabularySelection(selectedTerm = candidate.card.term, card = candidate.card),
        )
        return AppResult.Success(Unit)
    }

    override suspend fun updateVocabularyCard(card: VocabularyCard): AppResult<Unit> {
        persistedCards += card
        val selection = flow.value.vocabularySelection ?: return AppResult.Success(Unit)
        flow.value = flow.value.withSelection(selection.copy(card = card))
        return AppResult.Success(Unit)
    }

    override suspend fun submitTerm(term: String): AppResult<Boolean> {
        submittedTerms += term
        return submitTermResult
    }

    override suspend fun confirmVocabulary(card: VocabularyCard): AppResult<String> {
        confirmedCards += card
        return confirmVocabularyResult
    }

    // Place.

    var confirmPlaceResult: AppResult<String> = AppResult.Success("place-1")
    val persistedPlaceDrafts = mutableListOf<PlaceDraft>()
    val confirmedPlaces = mutableListOf<PlaceCard>()

    override suspend fun updatePlaceDraft(draft: PlaceDraft): AppResult<Unit> {
        persistedPlaceDrafts += draft
        val analysis = flow.value.analysis as? DraftAnalysis.Place ?: return AppResult.Success(Unit)
        flow.value = flow.value.copy(
            analysis = analysis.copy(draft = draft),
            draftEdited = flow.value.draftEdited || draft.candidates != analysis.draft.candidates,
        )
        return AppResult.Success(Unit)
    }

    override suspend fun confirmPlace(card: PlaceCard): AppResult<String> {
        confirmedPlaces += card
        return confirmPlaceResult
    }

    // Contact.

    var confirmContactResult: AppResult<String> = AppResult.Success("contact-1")
    val persistedContactDrafts = mutableListOf<ContactDraft>()
    val confirmedContacts = mutableListOf<ContactCard>()

    override suspend fun updateContactDraft(draft: ContactDraft): AppResult<Unit> {
        persistedContactDrafts += draft
        val analysis = flow.value.analysis as? DraftAnalysis.Contact ?: return AppResult.Success(Unit)
        flow.value = flow.value.copy(
            analysis = analysis.copy(draft = draft),
            draftEdited = flow.value.draftEdited || draft.candidates != analysis.draft.candidates,
        )
        return AppResult.Success(Unit)
    }

    override suspend fun confirmContact(card: ContactCard): AppResult<String> {
        confirmedContacts += card
        return confirmContactResult
    }

    // Task.

    var confirmTaskResult: AppResult<String> = AppResult.Success("task-1")
    val persistedTaskDrafts = mutableListOf<TaskDraft>()
    val confirmedTasks = mutableListOf<TaskCard>()

    override suspend fun updateTaskDraft(draft: TaskDraft): AppResult<Unit> {
        persistedTaskDrafts += draft
        val analysis = flow.value.analysis as? DraftAnalysis.Task ?: return AppResult.Success(Unit)
        flow.value = flow.value.copy(
            analysis = analysis.copy(draft = draft),
            draftEdited = flow.value.draftEdited || draft.candidates != analysis.draft.candidates,
        )
        return AppResult.Success(Unit)
    }

    override suspend fun confirmTask(card: TaskCard): AppResult<String> {
        confirmedTasks += card
        return confirmTaskResult
    }

    // Reminder.

    var confirmReminderResult: AppResult<String> = AppResult.Success("reminder-1")
    val persistedReminderDrafts = mutableListOf<ReminderDraft>()
    val confirmedReminders = mutableListOf<ReminderCard>()

    override suspend fun updateReminderDraft(draft: ReminderDraft): AppResult<Unit> {
        persistedReminderDrafts += draft
        val analysis = flow.value.analysis as? DraftAnalysis.Reminder ?: return AppResult.Success(Unit)
        flow.value = flow.value.copy(
            analysis = analysis.copy(draft = draft),
            draftEdited = flow.value.draftEdited || draft.candidates != analysis.draft.candidates,
        )
        return AppResult.Success(Unit)
    }

    override suspend fun confirmReminder(card: ReminderCard): AppResult<String> {
        confirmedReminders += card
        return confirmReminderResult
    }

    // Note.

    var confirmNoteResult: AppResult<String> = AppResult.Success("note-1")
    val persistedNoteDrafts = mutableListOf<NoteDraft>()
    val confirmedNotes = mutableListOf<NoteDraft>()

    override suspend fun updateNoteDraft(draft: NoteDraft): AppResult<Unit> {
        persistedNoteDrafts += draft
        val analysis = flow.value.analysis as? DraftAnalysis.Note ?: return AppResult.Success(Unit)
        flow.value = flow.value.copy(
            analysis = analysis.copy(draft = draft),
            draftEdited = flow.value.draftEdited || draft != analysis.draft,
        )
        return AppResult.Success(Unit)
    }

    override suspend fun confirmNote(draft: NoteDraft): AppResult<String> {
        confirmedNotes += draft
        return confirmNoteResult
    }

    override suspend fun pruneExpiredFlow(): AppResult<PruneResult> {
        pruneCalls++
        return pruneResult
    }

    /**
     * The two local writes re-emit, because the screens read their state back out of [flow] rather
     * than keeping a copy. A fake that only recorded the call would leave those screens frozen.
     */
    private fun PersistedFlow.withSelection(selection: VocabularySelection): PersistedFlow =
        copy(vocabularySelection = selection)
}
