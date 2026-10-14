package com.dong.remna.core.domain.analysis

import com.dong.remna.core.common.AppResult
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
import kotlinx.coroutines.flow.Flow

/**
 * An image Remna has been handed but has not copied yet: a Share Sheet payload or a Photo Picker
 * result.
 *
 * [uri] is a `content://` string the app holds only a temporary grant on, which is exactly why it
 * cannot be stored — [AnalysisFlowRepository.setPendingScreenshot] copies the bytes into Remna's
 * own cache first. [declaredMimeType] is what the sender claimed, and may be null or wrong; the
 * data layer resolves the real type before trusting it.
 *
 * [sample] is set only for the onboarding sample screenshots Remna draws itself. The flow keeps
 * it, so the screens can show the demo header and end the flow on the onboarding path.
 */
data class ScreenshotSource(val uri: String, val declaredMimeType: String? = null, val sample: SampleKind? = null)

/**
 * The in-flight analysis flow: one screenshot on its way to becoming a saved item of one kind.
 *
 * Replaces `AnalysisFlowProvider` in `expo/src/components/analysis-flow-provider.tsx`. It is a
 * `@Singleton` rather than a composition local because Home (its Resume affordance), intake and the
 * draft screen all read the same flow, and a composition local cannot outlive the composition
 * (PLAN.md → "Package layout").
 */
interface AnalysisFlowRepository {

    /** The stored flow, re-emitted on every write. Empty on a first launch. */
    val flow: Flow<PersistedFlow>

    /**
     * Stages [source] into app cache and makes it the flow's screenshot, discarding whatever the
     * flow held.
     *
     * The cleanup sequence is `setPendingScreenshot`'s in the Expo provider, and its order is not
     * negotiable: the previous draft is cancelled server-side and the previous cached file is
     * deleted before the new flow is written. **Asking the user first is the caller's job** — this
     * method discards without prompting, because a repository cannot show a dialog.
     *
     * Fails without touching the stored flow when the file is not PNG/JPEG/WebP or cannot be
     * copied, so a bad pick never costs the user the draft they already had.
     */
    suspend fun setPendingScreenshot(source: ScreenshotSource): AppResult<Unit>

    /**
     * Uploads the staged screenshot and stores what came back.
     *
     * A draft is written into the flow. An existing item clears the flow and deletes the cached
     * file, because that screenshot is already saved and there is nothing left to review.
     */
    suspend fun analyze(): AppResult<AnalyzeOutcome>

    /**
     * Throws the flow away: delete the pending Android event, cancel the draft server-side, delete
     * the cached file, reset.
     *
     * The Android event goes **first**, and the order is not cosmetic. Its id lives only inside the
     * flow this call is about to erase, so cancelling the server draft first and then failing to
     * delete the event would leave it in the user's calendar with nothing anywhere able to find it
     * again.
     */
    suspend fun reject(): AppResult<Unit>

    /**
     * [reject] without the server call, for a session that has ended.
     *
     * The flow belongs to the user who made it. After sign-out there is no access token, so the
     * draft cannot be cancelled on the server; the server deletes an unconfirmed draft within 24
     * hours on its own. The pending Android event and the cached file are still deleted here, in
     * the same order as [reject].
     */
    suspend fun discardLocal(): AppResult<Unit>

    /**
     * Stores the draft as the user has edited it, leaving the rest of the flow alone.
     *
     * Called on every change the draft screen makes, which is what `updateDraft` does in the Expo
     * provider. It is not an optimisation and it is not optional: the screen's edits live only in a
     * ViewModel until this runs, so without it a process death — or simply going Back to Home and
     * tapping **Resume draft** — would hand the user the model's original text instead of their own.
     *
     * A no-op when the flow holds no calendar analysis.
     */
    suspend fun updateCalendarDraft(draft: CalendarDraft): AppResult<Unit>

    /**
     * Writes down that the user wants this draft as [kind]. Makes no request.
     *
     * The first half of a switch, kept apart from [switchKind] on purpose: the kind is on disk
     * before any screen changes, so the switch screen does the same thing for a switch the user
     * just asked for and for one that is resumed after the app was closed.
     *
     * Fails when the flow holds no draft, or when the draft already has an Android event behind it
     * — switching then would leave that event in the calendar with no item for it.
     */
    suspend fun requestKindSwitch(kind: AnalysisKind): AppResult<Unit>

    /**
     * Sends the switch [requestKindSwitch] wrote down, and stores the draft that comes back.
     *
     * The server runs the model at most once per kind for one screenshot, so this can take as long
     * as [analyze] or answer at once. Asking for the kind the server is already on changes nothing
     * and answers that draft, which is why this is safe to call again after any failure.
     *
     * How it can end:
     * - A draft of the new kind. The word selection, the pending kind and the edited flag are
     *   cleared with the same write.
     * - `KIND_NOT_FOUND`: the screenshot holds nothing of that kind. The pending kind is cleared
     *   and the old draft stays exactly as it was.
     * - `SCAN_LIMIT_REACHED`: the user has no scan left this week. The pending kind is cleared and
     *   the old draft stays, so Resume does not send the blocked request again.
     * - `ANALYSIS_NOT_FOUND`: the draft is gone on the server. The flow is cleared.
     * - Any other failure: nothing is known about the server, so the pending kind **stays** and
     *   the next call sends the same request.
     */
    suspend fun switchKind(): AppResult<DraftAnalysis>

    /**
     * Turns the reviewed draft into a real calendar event and a saved item.
     *
     * The sequence is fixed and the reason is crash safety, not tidiness:
     *
     * 1. If a [PendingFinalization] already exists, **skip to step 5.** A resumed flow must never
     *    create a second event.
     * 2. Reserve the edited draft; the server answers with the resolved instants.
     * 3. Create the Android event from those instants.
     * 4. Persist the [PendingFinalization] **and wait for the write** before going on. A crash
     *    between 3 and 5 with nothing on disk strands a real event in the user's calendar forever.
     * 5. Finalize, then clear the flow and delete the cached screenshot.
     *
     * A failure at step 5 deliberately leaves the flow intact so the user can retry — except when
     * the server says the analysis is gone, in which case the event is deleted and the flow cleared,
     * because retrying could never succeed.
     *
     * @param calendarId a `CalendarContract.Calendars._ID`, already chosen by the user.
     * @param draft the draft as edited on screen, which may differ from the stored one.
     */
    suspend fun confirmCalendar(calendarId: String, draft: CalendarDraft): AppResult<ConfirmOutcome>

    /**
     * Records the candidate the user tapped, and copies its card into the flow to be edited.
     *
     * No request is made. The candidate's card arrived with the analyze answer, so the server
     * already knows everything this writes.
     *
     * `selectedTerm` keeps pointing at the candidate even after the user renames the term on the
     * review screen, which is why the selection stores the term and the card separately.
     *
     * A no-op when the flow holds no vocabulary analysis.
     */
    suspend fun selectCandidate(candidate: VocabularyCandidate): AppResult<Unit>

    /**
     * Stores the card as the user has edited it. The vocabulary twin of [updateCalendarDraft], and
     * needed for the same reason: without it, Back and Resume would hand back the model's text.
     *
     * A no-op when nothing has been selected yet.
     */
    suspend fun updateVocabularyCard(card: VocabularyCard): AppResult<Unit>

    /**
     * Asks the server to define a word the user typed, and selects it.
     *
     * The answer replaces the whole draft: the server appends the typed word as a candidate and
     * sets `selectedTerm`. A word already in the list costs no model call — the server matches the
     * term case-insensitively and only moves the selection.
     *
     * @return false when the server answered but selected nothing, so the screen can ask the user to
     *   pick a word from the sentence instead. An existing selection is kept in that case.
     */
    suspend fun submitTerm(term: String): AppResult<Boolean>

    /**
     * Saves the reviewed card and clears the flow.
     *
     * Far simpler than [confirmCalendar]: vocabulary has no reservation step and creates nothing on
     * the device, so there is no [PendingFinalization] and no crash-safety sequence to follow. One
     * finalize, then the cached screenshot is deleted and the flow is emptied.
     *
     * A failure leaves the flow intact so the user can try again.
     *
     * @return the saved item's id.
     */
    suspend fun confirmVocabulary(card: VocabularyCard): AppResult<String>

    /**
     * Stores the place draft as the review screen has it: the chosen place, and the user's edits.
     * The place twin of [updateCalendarDraft], and needed for the same reason.
     *
     * The draft counts as edited only when a place changed. Choosing another place of the draft is
     * not an edit, so a kind switch after it asks no question.
     *
     * A no-op when the flow holds no place analysis.
     */
    suspend fun updatePlaceDraft(draft: PlaceDraft): AppResult<Unit>

    /**
     * Saves the reviewed place and clears the flow. One finalize, as for a word: a place creates
     * nothing on the device. A failure leaves the flow as it is, so the user can try again.
     *
     * @return the saved item's id.
     */
    suspend fun confirmPlace(card: PlaceCard): AppResult<String>

    /** The contact twin of [updatePlaceDraft], with the same rule for "edited". */
    suspend fun updateContactDraft(draft: ContactDraft): AppResult<Unit>

    /**
     * Saves the reviewed contact and clears the flow, like [confirmPlace]. The rows of phones and
     * emails go to the server as the screen has them, so the server can name a wrong row.
     *
     * @return the saved item's id.
     */
    suspend fun confirmContact(card: ContactCard): AppResult<String>

    /** The task twin of [updatePlaceDraft], with the same rule for "edited". */
    suspend fun updateTaskDraft(draft: TaskDraft): AppResult<Unit>

    /**
     * Saves the reviewed task and clears the flow, like [confirmPlace]. Nothing is written to the
     * calendar here: "Add to calendar" is a button on the saved task.
     *
     * @return the saved item's id.
     */
    suspend fun confirmTask(card: TaskCard): AppResult<String>

    /** The reminder twin of [updatePlaceDraft], with the same rule for "edited". */
    suspend fun updateReminderDraft(draft: ReminderDraft): AppResult<Unit>

    /** Saves the reviewed reminder and clears the flow, like [confirmTask]. */
    suspend fun confirmReminder(card: ReminderCard): AppResult<String>

    /**
     * Stores the note draft as the review screen has it. The note twin of [updatePlaceDraft]. A
     * note has one card, so every change of the draft is an edit.
     *
     * A no-op when the flow holds no note analysis.
     */
    suspend fun updateNoteDraft(draft: NoteDraft): AppResult<Unit>

    /**
     * Saves the reviewed note and clears the flow, like [confirmPlace]. The link rows go to the
     * server as the screen has them, so the server can name a wrong row.
     *
     * @return the saved item's id.
     */
    suspend fun confirmNote(draft: NoteDraft): AppResult<String>

    /**
     * Drops a flow whose server-side draft has expired, and says what it had to throw away.
     *
     * Run once at app start. The server deletes unconfirmed drafts after 24 hours, so a flow older
     * than that can no longer be reserved or finalized — resuming it would only fail. Clearing it
     * up front means the user meets an empty Home instead of a draft that breaks when they touch it.
     *
     * A plain expired draft goes silently: nothing of the user's existed.
     *
     * An expired draft that had already produced a calendar event is **never deleted on the local
     * expiry alone**. Finalize may have worked on the server while the response was lost, so the
     * server is asked first with the same idempotent finalize that Retry uses:
     *
     * - The item is saved → the event stays, [PruneResult.FinishedSaving].
     * - `ANALYSIS_NOT_FOUND` → the event is deleted, [PruneResult.DeletedOrphanedEvent].
     * - Any other failure → the flow is kept exactly as it is, and the failure is returned.
     */
    suspend fun pruneExpiredFlow(): AppResult<PruneResult>
}
