package com.dong.remna.core.data.analysis

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.Dispatcher
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.common.RemnaDispatcher
import com.dong.remna.core.common.flatMap
import com.dong.remna.core.common.map
import com.dong.remna.core.data.calendar.AndroidCalendars
import com.dong.remna.core.data.network.AnalyzeClient
import com.dong.remna.core.data.network.ConnectivityChecker
import com.dong.remna.core.data.network.RemnaApi
import com.dong.remna.core.data.network.apiCall
import com.dong.remna.core.datastore.AnalysisFlowDataStore
import com.dong.remna.core.datastore.emptyFlow
import com.dong.remna.core.domain.analysis.AnalysisFlowRepository
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.analysis.AnalyzeOutcome
import com.dong.remna.core.domain.analysis.DraftAnalysis
import com.dong.remna.core.domain.analysis.PendingFinalization
import com.dong.remna.core.domain.analysis.PendingScreenshot
import com.dong.remna.core.domain.analysis.PersistedFlow
import com.dong.remna.core.domain.analysis.ScreenshotSource
import com.dong.remna.core.domain.analysis.VocabularySelection
import com.dong.remna.core.domain.analysis.isAnalysisGone
import com.dong.remna.core.domain.analysis.isKindNotFound
import com.dong.remna.core.domain.analysis.isScanLimitReached
import com.dong.remna.core.domain.analytics.AnalyticsEvent
import com.dong.remna.core.domain.analytics.AnalyticsTracker
import com.dong.remna.core.domain.analytics.track
import com.dong.remna.core.domain.calendar.CalendarDraft
import com.dong.remna.core.domain.calendar.ConfirmOutcome
import com.dong.remna.core.domain.calendar.NewCalendarEvent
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
import com.dong.remna.core.domain.usage.UsageRepository
import com.dong.remna.core.domain.vocabulary.VocabularyCandidate
import com.dong.remna.core.domain.vocabulary.VocabularyCard
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Port of the flow half of `expo/src/components/analysis-flow-provider.tsx`.
 *
 * There is no `MutableStateFlow` cache here, unlike the item repositories M3 will bring. The
 * DataStore file *is* the flow — it has to be, because it must survive process death — and holding
 * a second copy in memory would create two things that can disagree after a write fails.
 *
 * Every mutation runs under [writeLock]. The Expo provider gets away without one because JavaScript
 * is single-threaded; here a share intent arriving while Preview is mid-analyze is two coroutines
 * doing read-modify-write on the same file, and the loser would silently overwrite the winner.
 */
@Singleton
class DefaultAnalysisFlowRepository
@Inject
constructor(
    @param:AnalyzeClient private val analyzeApi: RemnaApi,
    private val api: RemnaApi,
    private val dataStore: AnalysisFlowDataStore,
    private val screenshots: ScreenshotCache,
    private val contextFactory: AnalysisContextFactory,
    private val connectivity: ConnectivityChecker,
    private val calendars: AndroidCalendars,
    private val usage: UsageRepository,
    private val analytics: AnalyticsTracker = AnalyticsTracker.None,
    private val clock: Clock,
    private val json: Json,
    @param:Dispatcher(RemnaDispatcher.IO) private val ioDispatcher: CoroutineDispatcher,
) : AnalysisFlowRepository {

    private val writeLock = Mutex()

    override val flow: Flow<PersistedFlow> = dataStore.flow

    override suspend fun setPendingScreenshot(source: ScreenshotSource): AppResult<Unit> = writeLock.withLock {
        // Staged before anything is discarded. A file Remna cannot read must cost the user a
        // message, not the draft they already had — which is the one ordering decision in this
        // method that the Expo version does not make, because there the copy happens in the
        // caller and a failure never reaches the provider at all.
        when (val staged = screenshots.stage(source)) {
            is AppResult.Failure -> staged

            is AppResult.Success -> {
                val current = dataStore.read()
                discard(current)
                dataStore.write(PersistedFlow(pendingScreenshot = staged.data, sample = source.sample))
            }
        }
    }

    override suspend fun analyze(): AppResult<AnalyzeOutcome> = writeLock.withLock {
        val current = dataStore.read()
        val screenshot = current.pendingScreenshot
            ?: return AppResult.Failure(DomainError.Unknown(IllegalStateException("No screenshot to analyze.")))

        analytics.track(AnalyticsEvent.analysisStarted())
        upload(screenshot, sample = current.sample != null)
            .also { answer -> refreshUsageAfter(answer) }
            .flatMap { response -> response.toAnalyzeOutcome(json) }
            .flatMap { outcome -> store(outcome, current) }
            .also { result ->
                when (result) {
                    is AppResult.Success -> when (val outcome = result.data) {
                        is AnalyzeOutcome.Draft -> analytics.track(
                            AnalyticsEvent.analysisCompleted(outcome.analysis.kind, false),
                        )

                        is AnalyzeOutcome.ExistingItem -> analytics.track(
                            AnalyticsEvent.analysisCompleted(outcome.kind, true),
                        )
                    }

                    is AppResult.Failure -> analytics.track(AnalyticsEvent.analysisFailed(result.error))
                }
            }
    }

    override suspend fun reject(): AppResult<Unit> = writeLock.withLock {
        discard(dataStore.read())
        dataStore.clear()
    }

    override suspend fun discardLocal(): AppResult<Unit> = writeLock.withLock {
        val current = dataStore.read()
        current.pendingFinalization?.let { pending -> calendars.deleteEvent(pending.androidEventId) }
        screenshots.delete(current.pendingScreenshot?.uri)
        dataStore.clear()
    }

    /**
     * Written straight through rather than debounced, deliberately.
     *
     * A debounce would spare the disk a few writes per sentence typed, at the cost of a window where
     * the newest keystrokes exist only in memory — and Back pops this screen and clears its
     * ViewModel, so that window would eat edits made in the last moment before leaving. DataStore
     * serialises writes and the payload is under a kilobyte; the Expo app persists on every change
     * too. If this ever shows up as jank, debouncing plus a lifecycle flush is the safe fix.
     */
    override suspend fun updateCalendarDraft(draft: CalendarDraft): AppResult<Unit> = writeLock.withLock {
        val current = dataStore.read()
        val analysis = current.analysis as? DraftAnalysis.Calendar ?: return AppResult.Success(Unit)
        dataStore.write(
            current.copy(
                analysis = analysis.copy(draft = draft),
                draftEdited = current.draftEdited || draft != analysis.draft,
            ),
        )
    }

    override suspend fun requestKindSwitch(kind: AnalysisKind): AppResult<Unit> = writeLock.withLock {
        val current = dataStore.read()
        val analysis = current.analysis
            ?: return AppResult.Failure(DomainError.Unknown(IllegalStateException("No draft to switch.")))
        // The Android event exists and only this flow knows its id. A switch would change the draft
        // under it and leave the event in the calendar with no item to own it.
        if (current.pendingFinalization != null) {
            return AppResult.Failure(DomainError.Unknown(IllegalStateException("The draft already has an event.")))
        }
        if (kind == analysis.kind) return AppResult.Success(Unit)
        dataStore.write(current.copy(pendingKindSwitch = kind))
    }

    /**
     * The second half of a switch. [requestKindSwitch] already wrote the kind down, and that write is
     * what makes a lost answer harmless: whatever happens to this call, the flow still says which
     * kind was asked for, and the same request can go out again.
     */
    override suspend fun switchKind(): AppResult<DraftAnalysis> = writeLock.withLock {
        val current = dataStore.read()
        val analysis = current.analysis
        val kind = current.pendingKindSwitch
        if (analysis == null || kind == null) {
            return AppResult.Failure(DomainError.Unknown(IllegalStateException("No kind switch is pending.")))
        }

        val answer = withContext(ioDispatcher) {
            apiCall(connectivity) {
                // The model may run, so this goes through the client with the long read timeout.
                analyzeApi.switchKind(analysis.analysisId, SwitchKindDto(kind.wireName(), contextFactory.create()))
            }
        }.also { response -> refreshUsageAfter(response) }
            .flatMap { response -> response.toDraftAnalysis(json) }

        when (answer) {
            // One write: a flow that held the new draft and the old word selection, even for a
            // moment, would be one the screens cannot draw.
            is AppResult.Success -> dataStore.write(
                current.copy(
                    analysis = answer.data,
                    vocabularySelection = null,
                    pendingKindSwitch = null,
                    draftEdited = false,
                ),
            ).flatMap { answer }

            is AppResult.Failure -> when {
                // The server did not switch, so the old draft is still the right one on both sides.
                answer.error.isKindNotFound ->
                    dataStore.write(current.copy(pendingKindSwitch = null)).flatMap { answer }

                // The server did not switch, and the same request gets the same answer until the
                // week ends. The pending kind goes, so Resume opens the old draft and does not
                // send the blocked request again.
                answer.error.isScanLimitReached ->
                    dataStore.write(current.copy(pendingKindSwitch = null)).flatMap { answer }

                // The draft no longer exists on the server. Nothing in this flow can be confirmed.
                answer.error.isAnalysisGone -> {
                    screenshots.delete(current.pendingScreenshot?.uri)
                    dataStore.clear().flatMap { answer }
                }

                // No clear answer: the server may or may not have switched. The pending kind stays,
                // so Retry and Resume send the same request.
                else -> answer
            }
        }
    }

    /**
     * PLAN.md's confirm sequence, step for step. The numbered comments are the specification, not
     * decoration — if this method is ever rearranged, the ordering is what has to survive.
     */
    override suspend fun confirmCalendar(calendarId: String, draft: CalendarDraft): AppResult<ConfirmOutcome> =
        writeLock.withLock {
            val current = dataStore.read()
            val analysis = current.analysis as? DraftAnalysis.Calendar
                ?: return AppResult.Failure(DomainError.Unknown(IllegalStateException("No calendar draft to confirm.")))

            // 1. A flow that already carries a pending finalization has an event on the device. Reserving
            //    and inserting again would give the user two of the same appointment.
            val pending = current.pendingFinalization
            if (pending != null) return finalize(pending, current)

            // 2. The server resolves the wall-clock draft into real instants, in the draft's own zone.
            val reservation = when (val reserved = reserve(analysis.analysisId, draft)) {
                is AppResult.Failure -> return reserved
                is AppResult.Success -> reserved.data
            }
            if (reservation is ReserveOutcome.AlreadySaved) {
                // Confirmed somewhere else — the Expo app on this same phone shares this backend. Nothing
                // was created here, so there is nothing to undo; just stop carrying a flow that is done.
                screenshots.delete(current.pendingScreenshot?.uri)
                dataStore.clear()
                return AppResult.Success(ConfirmOutcome.AlreadySaved(reservation.itemId))
            }

            // 3. Build the event from the server's instants, never from the local strings.
            val reserved = reservation as ReserveOutcome.Reserved
            val eventId = when (val created = createEvent(calendarId, draft, reserved)) {
                is AppResult.Failure -> return created
                is AppResult.Success -> created.data
            }

            // 4. Write it down and WAIT. Everything after this point is recoverable; a crash before it
            //    is not, because the event id would exist only in this coroutine's memory.
            val finalization = PendingFinalization(
                analysisId = analysis.analysisId,
                androidCalendarId = calendarId,
                androidEventId = eventId,
            )
            val stored = current.copy(pendingFinalization = finalization)
            when (val written = dataStore.write(stored)) {
                is AppResult.Failure -> {
                    // The one case where rolling back is right: nothing knows about this event yet, and
                    // leaving it behind would be an appointment the user never confirmed.
                    calendars.deleteEvent(eventId)
                    return written
                }

                is AppResult.Success -> Unit
            }

            // 5. Record it server-side.
            finalize(finalization, stored)
        }

    override suspend fun selectCandidate(candidate: VocabularyCandidate): AppResult<Unit> = writeLock.withLock {
        val current = dataStore.read()
        if (current.analysis !is DraftAnalysis.Vocabulary) return AppResult.Success(Unit)

        // The term is a frozen pointer at the candidate; the card is the copy the user will edit.
        // Keeping them apart is what lets the review screen rename the term without losing the
        // candidate it came from.
        dataStore.write(
            current.copy(
                vocabularySelection = VocabularySelection(
                    selectedTerm = candidate.card.term,
                    card = candidate.card,
                ),
            ),
        )
    }

    /** The vocabulary twin of [updateCalendarDraft], written straight through for the same reason. */
    override suspend fun updateVocabularyCard(card: VocabularyCard): AppResult<Unit> = writeLock.withLock {
        val current = dataStore.read()
        val selection = current.vocabularySelection ?: return AppResult.Success(Unit)
        dataStore.write(
            current.copy(
                vocabularySelection = selection.copy(card = card),
                draftEdited = current.draftEdited || card != selection.card,
            ),
        )
    }

    override suspend fun submitTerm(term: String): AppResult<Boolean> = writeLock.withLock {
        val current = dataStore.read()
        val analysis = current.analysis as? DraftAnalysis.Vocabulary
            ?: return AppResult.Failure(DomainError.Unknown(IllegalStateException("No vocabulary draft.")))

        val response = withContext(ioDispatcher) {
            apiCall(connectivity) {
                api.selectTerm(analysis.analysisId, SelectTermDto(term, contextFactory.language()))
            }
        }
        val draft = when (response) {
            is AppResult.Failure -> return response
            is AppResult.Success -> response.data.draft.toDomain()
        }

        // The server appends the typed word and sets selectedTerm. When it selects nothing, the
        // previous selection stays: a lookup that went nowhere must not cost the user the word they
        // had already picked.
        val selected = draft.candidates.firstOrNull { it.card.term == draft.selectedTerm }
        dataStore.write(
            current.copy(
                analysis = analysis.copy(draft = draft),
                vocabularySelection = selected
                    ?.let { VocabularySelection(selectedTerm = it.card.term, card = it.card) }
                    ?: current.vocabularySelection,
            ),
        ).map { selected != null }
    }

    /**
     * Far shorter than [confirmCalendar], and the reason is worth stating: vocabulary has no
     * reservation step and writes nothing to the device, so there is no [PendingFinalization] and no
     * ordering to protect. One call, then clear.
     */
    override suspend fun confirmVocabulary(card: VocabularyCard): AppResult<String> = writeLock.withLock {
        val current = dataStore.read()
        val analysis = current.analysis as? DraftAnalysis.Vocabulary
            ?: return AppResult.Failure(DomainError.Unknown(IllegalStateException("No word to confirm.")))

        val response = withContext(ioDispatcher) {
            apiCall(connectivity) { api.finalizeVocabulary(analysis.analysisId, card.toDto()) }
        }
        val envelope = when (response) {
            // The flow is left exactly as it is, so the user can tap Save word again.
            is AppResult.Failure -> return response

            is AppResult.Success -> response.data
        }
        val itemId = envelope.item?.id
            ?: return AppResult.Failure(DomainError.Unknown(IllegalStateException("Finalize returned no item.")))

        screenshots.delete(current.pendingScreenshot?.uri)
        return dataStore.clear().map {
            current.analysis?.let { analytics.track(AnalyticsEvent.itemSaved(it.kind)) }
            itemId
        }
    }

    /** The place twin of [updateCalendarDraft], written straight through for the same reason. */
    override suspend fun updatePlaceDraft(draft: PlaceDraft): AppResult<Unit> = writeLock.withLock {
        val current = dataStore.read()
        val analysis = current.analysis as? DraftAnalysis.Place ?: return AppResult.Success(Unit)
        dataStore.write(
            current.copy(
                analysis = analysis.copy(draft = draft),
                // Only the places are compared: another `selected` is a look at another place, not
                // an edit, and a kind switch must not ask about it.
                draftEdited = current.draftEdited || draft.candidates != analysis.draft.candidates,
            ),
        )
    }

    /** One call, then clear, like [confirmVocabulary]: a place writes nothing to the device. */
    override suspend fun confirmPlace(card: PlaceCard): AppResult<String> = writeLock.withLock {
        val current = dataStore.read()
        val analysis = current.analysis as? DraftAnalysis.Place
            ?: return AppResult.Failure(DomainError.Unknown(IllegalStateException("No place to confirm.")))

        val response = withContext(ioDispatcher) {
            apiCall(connectivity) { api.finalizePlace(analysis.analysisId, card.toBody()) }
        }
        val envelope = when (response) {
            // The flow is left exactly as it is, so the user can tap Save place again.
            is AppResult.Failure -> return response

            is AppResult.Success -> response.data
        }
        val itemId = envelope.item?.id
            ?: return AppResult.Failure(DomainError.Unknown(IllegalStateException("Finalize returned no item.")))

        screenshots.delete(current.pendingScreenshot?.uri)
        return dataStore.clear().map {
            current.analysis?.let { analytics.track(AnalyticsEvent.itemSaved(it.kind)) }
            itemId
        }
    }

    /** The contact twin of [updatePlaceDraft]. */
    override suspend fun updateContactDraft(draft: ContactDraft): AppResult<Unit> = writeLock.withLock {
        val current = dataStore.read()
        val analysis = current.analysis as? DraftAnalysis.Contact ?: return AppResult.Success(Unit)
        dataStore.write(
            current.copy(
                analysis = analysis.copy(draft = draft),
                draftEdited = current.draftEdited || draft.candidates != analysis.draft.candidates,
            ),
        )
    }

    /** One call, then clear, like [confirmPlace]. */
    override suspend fun confirmContact(card: ContactCard): AppResult<String> = writeLock.withLock {
        val current = dataStore.read()
        val analysis = current.analysis as? DraftAnalysis.Contact
            ?: return AppResult.Failure(DomainError.Unknown(IllegalStateException("No contact to confirm.")))

        val response = withContext(ioDispatcher) {
            apiCall(connectivity) { api.finalizeContact(analysis.analysisId, card.toBody()) }
        }
        val envelope = when (response) {
            // The flow is left exactly as it is, so the user can tap Save contact again.
            is AppResult.Failure -> return response

            is AppResult.Success -> response.data
        }
        val itemId = envelope.item?.id
            ?: return AppResult.Failure(DomainError.Unknown(IllegalStateException("Finalize returned no item.")))

        screenshots.delete(current.pendingScreenshot?.uri)
        return dataStore.clear().map {
            current.analysis?.let { analytics.track(AnalyticsEvent.itemSaved(it.kind)) }
            itemId
        }
    }

    /** The task twin of [updatePlaceDraft]. */
    override suspend fun updateTaskDraft(draft: TaskDraft): AppResult<Unit> = writeLock.withLock {
        val current = dataStore.read()
        val analysis = current.analysis as? DraftAnalysis.Task ?: return AppResult.Success(Unit)
        dataStore.write(
            current.copy(
                analysis = analysis.copy(draft = draft),
                draftEdited = current.draftEdited || draft.candidates != analysis.draft.candidates,
            ),
        )
    }

    /** One call, then clear, like [confirmPlace]. The calendar is a button on the saved task. */
    override suspend fun confirmTask(card: TaskCard): AppResult<String> = writeLock.withLock {
        val current = dataStore.read()
        val analysis = current.analysis as? DraftAnalysis.Task
            ?: return AppResult.Failure(DomainError.Unknown(IllegalStateException("No task to confirm.")))
        finalizeAndClear(current) { api.finalizeTask(analysis.analysisId, card.toBody()) }
    }

    /** The reminder twin of [updatePlaceDraft]. */
    override suspend fun updateReminderDraft(draft: ReminderDraft): AppResult<Unit> = writeLock.withLock {
        val current = dataStore.read()
        val analysis = current.analysis as? DraftAnalysis.Reminder ?: return AppResult.Success(Unit)
        dataStore.write(
            current.copy(
                analysis = analysis.copy(draft = draft),
                draftEdited = current.draftEdited || draft.candidates != analysis.draft.candidates,
            ),
        )
    }

    /** One call, then clear, like [confirmTask]. */
    override suspend fun confirmReminder(card: ReminderCard): AppResult<String> = writeLock.withLock {
        val current = dataStore.read()
        val analysis = current.analysis as? DraftAnalysis.Reminder
            ?: return AppResult.Failure(DomainError.Unknown(IllegalStateException("No reminder to confirm.")))
        finalizeAndClear(current) { api.finalizeReminder(analysis.analysisId, card.toBody()) }
    }

    /** The note twin of [updatePlaceDraft]. A note has one card, so a changed draft is an edit. */
    override suspend fun updateNoteDraft(draft: NoteDraft): AppResult<Unit> = writeLock.withLock {
        val current = dataStore.read()
        val analysis = current.analysis as? DraftAnalysis.Note ?: return AppResult.Success(Unit)
        dataStore.write(
            current.copy(
                analysis = analysis.copy(draft = draft),
                draftEdited = current.draftEdited || draft != analysis.draft,
            ),
        )
    }

    /** One call, then clear, like [confirmTask]. */
    override suspend fun confirmNote(draft: NoteDraft): AppResult<String> = writeLock.withLock {
        val current = dataStore.read()
        val analysis = current.analysis as? DraftAnalysis.Note
            ?: return AppResult.Failure(DomainError.Unknown(IllegalStateException("No note to confirm.")))
        finalizeAndClear(current) { api.finalizeNote(analysis.analysisId, draft.toBody()) }
    }

    /**
     * The finalize of a kind that writes nothing to the device: one call, then the cached
     * screenshot is deleted and the flow cleared. A failure leaves the flow as it is, so the user
     * can tap Save again. Called with [writeLock] held.
     */
    private suspend fun finalizeAndClear(
        current: PersistedFlow,
        finalize: suspend () -> FinalizeEnvelopeDto,
    ): AppResult<String> {
        val response = withContext(ioDispatcher) { apiCall(connectivity) { finalize() } }
        val envelope = when (response) {
            is AppResult.Failure -> return response
            is AppResult.Success -> response.data
        }
        val itemId = envelope.item?.id
            ?: return AppResult.Failure(DomainError.Unknown(IllegalStateException("Finalize returned no item.")))

        screenshots.delete(current.pendingScreenshot?.uri)
        return dataStore.clear().map {
            current.analysis?.let { analytics.track(AnalyticsEvent.itemSaved(it.kind)) }
            itemId
        }
    }

    override suspend fun pruneExpiredFlow(): AppResult<PruneResult> = writeLock.withLock {
        val current = dataStore.read()
        val analysis = current.analysis ?: return AppResult.Success(PruneResult.Nothing)
        if (!hasExpired(analysis.expiresAt)) return AppResult.Success(PruneResult.Nothing)

        // An event exists, so the local expiry is not enough to delete it. Ask the server first.
        val pending = current.pendingFinalization
        if (pending != null) return pruneWithEvent(pending, current)

        screenshots.delete(current.pendingScreenshot?.uri)

        // The server has already dropped the draft on its own timer, so no cancel is sent: it would
        // be a request that can only 404.
        return dataStore.clear().map { PruneResult.DroppedDraft }
    }

    /**
     * The prune for an expired flow that already created an Android event.
     *
     * The stored `expiresAt` cannot show whether finalize already worked. The server may have saved
     * the item while the response was lost; the server then removes the expiry, but the app never
     * learns the new value. So this sends the same finalize that **Retry saving** sends:
     *
     * - The server returns the item → keep the event, clear the flow.
     * - The server answers `ANALYSIS_NOT_FOUND` → `failedFinalize` deletes the event and clears the flow.
     * - Any other failure (offline, server down) → change nothing. The next app start asks again.
     *
     * Why finalize and not a read: finalize is idempotent (safe to send many times), and it also
     * finishes the save when the server still has the draft, for example when the phone clock is ahead.
     */
    private suspend fun pruneWithEvent(pending: PendingFinalization, current: PersistedFlow): AppResult<PruneResult> =
        when (val finalized = finalize(pending, current)) {
            is AppResult.Success -> AppResult.Success(PruneResult.FinishedSaving)

            is AppResult.Failure -> when (finalized.error) {
                DomainError.DraftExpiredWithEvent -> AppResult.Success(PruneResult.DeletedOrphanedEvent)
                DomainError.DraftExpiredEventLeft -> AppResult.Success(PruneResult.OrphanedEventLeft)
                else -> finalized
            }
        }

    /**
     * Step 5, on its own because step 1 jumps straight to it.
     *
     * Finalize is idempotent server-side — an analysis that already has an item hands that item back
     * instead of creating a second one — so a retry after a lost response is safe, and that is what
     * makes `Retry saving` trustworthy.
     */
    private suspend fun finalize(pending: PendingFinalization, current: PersistedFlow): AppResult<ConfirmOutcome> {
        val response = withContext(ioDispatcher) {
            apiCall(connectivity) {
                api.finalizeCalendar(
                    analysisId = pending.analysisId,
                    body = FinalizeCalendarDto(
                        androidCalendarId = pending.androidCalendarId,
                        androidEventId = pending.androidEventId,
                    ),
                )
            }
        }

        val envelope = when (response) {
            is AppResult.Failure -> return failedFinalize(response.error, pending, current)
            is AppResult.Success -> response.data
        }
        val itemId = envelope.item?.id
            ?: return AppResult.Failure(DomainError.Unknown(IllegalStateException("Finalize returned no item.")))

        screenshots.delete(current.pendingScreenshot?.uri)
        return dataStore.clear().map {
            analytics.track(AnalyticsEvent.itemSaved(AnalysisKind.Calendar))
            ConfirmOutcome.Saved(itemId)
        }
    }

    /**
     * What to do when finalize will not go through.
     *
     * Almost always: keep the flow exactly as it is. The event exists, the pending finalization is
     * on disk, and `Retry saving` finishes the job once the network or the backend comes back.
     *
     * The exception is the server reporting that the analysis is gone, which means the draft expired
     * while an event was already sitting in the user's calendar. Retrying can never succeed, so the
     * event is deleted and the flow cleared — and the user is told, because an appointment vanishing
     * from their calendar without a word would read as a bug.
     *
     * **The delete is checked**, because the flow is cleared either way and the message differs. A
     * delete can fail on a permission that has gone since the event was created, and the user is the
     * only one who can finish the job once this method has thrown the event's id away.
     */
    private suspend fun failedFinalize(
        error: DomainError,
        pending: PendingFinalization,
        current: PersistedFlow,
    ): AppResult<ConfirmOutcome> {
        if (!error.isAnalysisGone) return AppResult.Failure(error)

        val deleted = calendars.deleteEvent(pending.androidEventId) is AppResult.Success
        screenshots.delete(current.pendingScreenshot?.uri)
        dataStore.clear()
        return AppResult.Failure(
            if (deleted) DomainError.DraftExpiredWithEvent else DomainError.DraftExpiredEventLeft,
        )
    }

    private suspend fun reserve(analysisId: String, draft: CalendarDraft): AppResult<ReserveOutcome> {
        val response = withContext(ioDispatcher) {
            apiCall(connectivity) { api.reserveCalendar(analysisId, draft.toReservationDraftDto()) }
        }

        return response.flatMap { body ->
            val savedItemId = body.item?.id
            when {
                savedItemId != null -> AppResult.Success(ReserveOutcome.AlreadySaved(savedItemId))

                body.startAt != null && body.endAt != null ->
                    AppResult.Success(ReserveOutcome.Reserved(body.startAt, body.endAt))

                else -> AppResult.Failure(
                    DomainError.Unknown(IllegalStateException("Reservation returned neither instants nor an item.")),
                )
            }
        }
    }

    private suspend fun createEvent(
        calendarId: String,
        draft: CalendarDraft,
        reserved: ReserveOutcome.Reserved,
    ): AppResult<String> {
        val startAt = parseInstant(reserved.startAt)
        val endAt = parseInstant(reserved.endAt)
        if (startAt == null || endAt == null) {
            return AppResult.Failure(
                DomainError.Unknown(IllegalStateException("Reservation returned unreadable instants.")),
            )
        }

        return calendars.createEvent(
            calendarId = calendarId,
            event = NewCalendarEvent(
                // The server rejects a blank title before it ever reserves, so by here it is set.
                title = draft.title.orEmpty(),
                startAtEpochMillis = startAt,
                endAtEpochMillis = endAt,
                timeZone = draft.timeZone,
                location = draft.location,
                notes = draft.notes,
                reminderMinutesBeforeStart = draft.reminderMinutesBeforeStart,
            ),
        )
    }

    private fun parseInstant(value: String): Long? = runCatching { Instant.parse(value).toEpochMilli() }.getOrNull()

    private fun hasExpired(expiresAt: String): Boolean {
        // An unreadable expiry is treated as not expired. Throwing the flow away over a string this
        // code failed to understand would cost the user real work for a parsing bug.
        val expiry = runCatching { Instant.parse(expiresAt) }.getOrNull() ?: return false
        return !expiry.isAfter(clock.instant())
    }

    /** Which of the two shapes `POST /analyses/{id}/reservation` answered with. */
    private sealed interface ReserveOutcome {
        data class Reserved(val startAt: String, val endAt: String) : ReserveOutcome

        data class AlreadySaved(val itemId: String) : ReserveOutcome
    }

    private suspend fun store(outcome: AnalyzeOutcome, current: PersistedFlow): AppResult<AnalyzeOutcome> {
        val written = when (outcome) {
            // A new draft: nothing was edited yet and no switch is on the way.
            is AnalyzeOutcome.Draft -> dataStore.write(
                current.copy(analysis = outcome.analysis, pendingKindSwitch = null, draftEdited = false),
            )

            // Identical bytes were analyzed and confirmed before, so there is nothing left to
            // review and the staged copy is dead weight.
            is AnalyzeOutcome.ExistingItem -> {
                screenshots.delete(current.pendingScreenshot?.uri)
                dataStore.write(emptyFlow)
            }
        }
        return written.flatMap { AppResult.Success(outcome) }
    }

    /**
     * Loads the scan usage again after the server answered a request that can cost a scan, so the
     * Profile tab and the limit sheet show the new numbers.
     *
     * Only after an HTTP answer. With no answer the server is not reachable, and a second request
     * would only make the user wait longer for the failure message. A failed refresh changes
     * nothing: the last value stays.
     */
    private suspend fun refreshUsageAfter(answer: AppResult<*>) {
        val answered = answer is AppResult.Success || (answer as? AppResult.Failure)?.error is DomainError.Api
        if (answered) usage.refresh()
    }

    /** @param sample true for an onboarding sample. The server then counts no scan for it. */
    private suspend fun upload(screenshot: PendingScreenshot, sample: Boolean): AppResult<AnalyzeResponseDto> {
        val file = screenshots.fileOf(screenshot)
            // The staged copy is gone: Android reclaimed the cache directory under storage
            // pressure, which it is entitled to do at any time. Reported as a copy failure because
            // that is what the user has to fix — pick the screenshot again.
            ?: return AppResult.Failure(DomainError.ScreenshotCopyFailed)

        val part = MultipartBody.Part.createFormData(
            "screenshot",
            screenshot.name,
            file.asRequestBody(screenshot.mimeType.wireValue.toMediaType()),
        )
        val context = json
            .encodeToString(AnalysisContextDto.serializer(), contextFactory.create().copy(sample = sample))
            .toRequestBody(TEXT_PLAIN)

        return withContext(ioDispatcher) {
            apiCall(connectivity) {
                analyzeApi.analyze(
                    idempotencyKey = screenshot.idempotencyKey,
                    screenshot = part,
                    context = context,
                )
            }
        }
    }

    /**
     * The teardown half of the Expo provider's `setPendingScreenshot` and `reject`: delete the
     * pending Android event, cancel the draft server-side, then delete the staged file.
     *
     * **The event goes first, and that is the whole point of the ordering.** Its id lives only
     * inside the flow being erased. Cancel the server draft first, fail to delete the event, and it
     * stays in the user's calendar with nothing anywhere able to find it again — which is exactly
     * the failure `replace_body_with_event` promises will not happen.
     *
     * A failed delete does not stop the reset, for the same reason a failed cancel does not: the
     * user asked for this draft to go away, and refusing would leave them staring at work they have
     * already thrown out. `deleteEvent` treats an event that is already gone as success, so the
     * common causes of failure here are a revoked permission or a provider error, not a stale id.
     */
    private suspend fun discard(current: PersistedFlow) {
        current.pendingFinalization?.let { pending -> calendars.deleteEvent(pending.androidEventId) }
        current.analysis?.let { analysis -> cancelDraft(analysis.analysisId) }
        screenshots.delete(current.pendingScreenshot?.uri)
    }

    /**
     * A failed cancel does not stop the reset.
     *
     * The alternative is worse: the user rejected this draft, and refusing to clear it would leave
     * them staring at work they have already thrown away because a request they never made did not
     * go through. The server purges an unconfirmed draft within 24 hours on its own
     * (`DRAFT_LIFETIME_MS` in `analysis.service.ts`), so the cost of giving up here is a row that
     * expires by itself.
     */
    private suspend fun cancelDraft(analysisId: String) {
        withContext(ioDispatcher) { apiCall(connectivity) { api.cancelAnalysis(analysisId) } }
    }

    private companion object {
        /**
         * The `context` part is a form field carrying JSON text, not a JSON request body. The
         * backend reads it with `@Body('context')` and calls `JSON.parse` itself.
         */
        val TEXT_PLAIN = "text/plain".toMediaType()
    }
}
