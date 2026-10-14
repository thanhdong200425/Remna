package com.dong.remna.feature.draft.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.feature.draft.ui.calendar.DraftRoute
import com.dong.remna.feature.draft.ui.contact.ReviewContactRoute
import com.dong.remna.feature.draft.ui.note.ReviewNoteRoute
import com.dong.remna.feature.draft.ui.place.ReviewPlaceRoute
import com.dong.remna.feature.draft.ui.reminder.ReviewReminderRoute
import com.dong.remna.feature.draft.ui.switchkind.SwitchKindRoute
import com.dong.remna.feature.draft.ui.task.ReviewTaskRoute
import com.dong.remna.feature.draft.ui.vocabulary.ChooseWordRoute
import com.dong.remna.feature.draft.ui.vocabulary.ReviewWordRoute
import kotlinx.serialization.Serializable

/** `app/draft.tsx`, the calendar half. */
@Serializable
data object Draft : NavKey

/** `app/choose-word.tsx` — vocabulary only. */
@Serializable
data object ChooseWord : NavKey

/**
 * `app/draft.tsx`, the vocabulary half.
 *
 * Expo puts both cards behind one route and picks by `analysis.kind`. Here they are two keys, so
 * each destination draws one screen and nothing has to read the repository to find out which. The
 * divergence is recorded in `android/PLAN.md`.
 */
@Serializable
data object ReviewWord : NavKey

/** The review screen of a place draft. New in step 3. */
@Serializable
data object ReviewPlace : NavKey

/** The review screen of a contact draft. New in step 3. */
@Serializable
data object ReviewContact : NavKey

/** The review screen of a task draft. New in step 4. */
@Serializable
data object ReviewTask : NavKey

/** The review screen of a reminder draft. New in step 4. */
@Serializable
data object ReviewReminder : NavKey

/** The review screen of a note draft. New in step 5. */
@Serializable
data object ReviewNote : NavKey

/**
 * The wait while a draft moves to another kind. New in step 1b.
 *
 * It carries no kind. The kind is in the stored flow before this key is pushed, and that is what
 * lets Home's Resume open the very same destination for a switch that never got its answer.
 */
@Serializable
data object SwitchKind : NavKey

/**
 * Every way a flow screen can end, handed in by [com.dong.remna.navigation.RemnaNavDisplay].
 *
 * The screens themselves never touch the back stack, for the same reason the design-system header
 * does not.
 *
 * @param onSaved the event was created and the item finalized: its id, and the calendar's own name.
 * @param onAlreadySaved the backend already had this item, so nothing was created here.
 * @param onExpiredWithEvent the draft expired with a calendar event behind it. The flag says whether
 *   Remna could delete that event; when it could not, only the user can.
 * @param onLeft discarded, or there was nothing here to show. Quietly.
 * @param onOpenChooseWord word choice comes next, or comes first.
 * @param onOpenReview a word is chosen; the review card is next.
 * @param onItemSaved an item of this kind was saved, with its id. An event uses [onSaved], because
 *   its message names the calendar.
 * @param onOpenSwitchKind the user chose another kind; the switch screen replaces the draft.
 * @param onKindSwitched the draft is on this kind now; open its first screen.
 * @param onKindNotFound the screenshot holds nothing of the first kind. Back to the draft of the
 *   second, with a message.
 * @param onKindSwitchBlocked the user has no scan left this week, so the switch did not happen.
 *   Back to the draft of this kind, with the limit sheet.
 * @param onDraftExpired the draft was gone on the server when the switch was sent.
 * @param onBack the header's back arrow. Leaves the flow on disk, so Home can offer Resume draft.
 * @param onSampleFinished an onboarding sample was saved (true) or discarded (false), with the
 *   number of steps of that demo. Used instead of [onSaved], [onWordSaved] and [onLeft] for a
 *   sample flow.
 */
@Suppress("LongParameterList")
fun EntryProviderScope<NavKey>.draftEntries(
    onSaved: (itemId: String, calendarTitle: String) -> Unit,
    onAlreadySaved: () -> Unit,
    onExpiredWithEvent: (eventRemoved: Boolean) -> Unit,
    onLeft: () -> Unit,
    onOpenChooseWord: () -> Unit,
    onOpenReview: () -> Unit,
    onItemSaved: (kind: AnalysisKind, itemId: String) -> Unit,
    onOpenSwitchKind: () -> Unit,
    onKindSwitched: (AnalysisKind) -> Unit,
    onKindNotFound: (asked: AnalysisKind, backTo: AnalysisKind) -> Unit,
    onKindSwitchBlocked: (backTo: AnalysisKind) -> Unit,
    onDraftExpired: () -> Unit,
    onBack: () -> Unit,
    onSampleFinished: (saved: Boolean, demoSteps: Int) -> Unit,
) {
    entry<Draft> {
        DraftRoute(
            onSaved = onSaved,
            onAlreadySaved = onAlreadySaved,
            onExpiredWithEvent = onExpiredWithEvent,
            onLeft = onLeft,
            onOpenChooseWord = onOpenChooseWord,
            onOpenSwitchKind = onOpenSwitchKind,
            onSampleFinished = onSampleFinished,
        )
    }
    entry<ChooseWord> {
        ChooseWordRoute(
            onOpenReview = onOpenReview,
            onLeft = onLeft,
            onBack = onBack,
            onOpenSwitchKind = onOpenSwitchKind,
            onSampleFinished = onSampleFinished,
        )
    }
    entry<SwitchKind> {
        SwitchKindRoute(
            onSwitched = onKindSwitched,
            onNothingFound = onKindNotFound,
            onScanLimitReached = onKindSwitchBlocked,
            onExpired = onDraftExpired,
            onLeft = onLeft,
            onBack = onBack,
        )
    }
    entry<ReviewPlace> {
        ReviewPlaceRoute(
            onSaved = { itemId -> onItemSaved(AnalysisKind.Place, itemId) },
            onLeft = onLeft,
            onBack = onBack,
            onOpenSwitchKind = onOpenSwitchKind,
            onSampleFinished = onSampleFinished,
        )
    }
    entry<ReviewContact> {
        ReviewContactRoute(
            onSaved = { itemId -> onItemSaved(AnalysisKind.Contact, itemId) },
            onLeft = onLeft,
            onBack = onBack,
            onOpenSwitchKind = onOpenSwitchKind,
            onSampleFinished = onSampleFinished,
        )
    }
    entry<ReviewTask> {
        ReviewTaskRoute(
            onSaved = { itemId -> onItemSaved(AnalysisKind.Task, itemId) },
            onLeft = onLeft,
            onBack = onBack,
            onOpenSwitchKind = onOpenSwitchKind,
            onSampleFinished = onSampleFinished,
        )
    }
    entry<ReviewReminder> {
        ReviewReminderRoute(
            onSaved = { itemId -> onItemSaved(AnalysisKind.Reminder, itemId) },
            onLeft = onLeft,
            onBack = onBack,
            onOpenSwitchKind = onOpenSwitchKind,
            onSampleFinished = onSampleFinished,
        )
    }
    entry<ReviewNote> {
        ReviewNoteRoute(
            onSaved = { itemId -> onItemSaved(AnalysisKind.Note, itemId) },
            onLeft = onLeft,
            onBack = onBack,
            onOpenSwitchKind = onOpenSwitchKind,
            onSampleFinished = onSampleFinished,
        )
    }
    entry<ReviewWord> {
        ReviewWordRoute(
            onSaved = { itemId -> onItemSaved(AnalysisKind.Vocabulary, itemId) },
            onOpenChooseWord = onOpenChooseWord,
            onLeft = onLeft,
            onBack = onBack,
            onSampleFinished = onSampleFinished,
        )
    }
}
