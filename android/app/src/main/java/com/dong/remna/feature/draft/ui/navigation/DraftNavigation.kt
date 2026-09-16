package com.dong.remna.feature.draft.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.dong.remna.feature.draft.ui.calendar.DraftRoute
import com.dong.remna.navigation.StubScreen
import kotlinx.serialization.Serializable

/** `app/draft.tsx` — the calendar card or the vocabulary card, chosen by `analysis.kind`. */
@Serializable
data object Draft : NavKey

/** `app/choose-word.tsx` — vocabulary only. */
@Serializable
data object ChooseWord : NavKey

/**
 * Every way the draft screen can end, handed in by [com.dong.remna.navigation.RemnaNavDisplay].
 *
 * They all lead Home; what differs is what Home then says. The screen itself never touches the back
 * stack, for the same reason the design-system header does not.
 *
 * @param onSaved the event was created and the item finalized, with the calendar's own name.
 * @param onAlreadySaved the backend already had this item, so nothing was created here.
 * @param onExpiredWithEvent the draft expired with a calendar event behind it. The flag says whether
 *   Remna could delete that event; when it could not, only the user can.
 * @param onLeft discarded, or there was nothing here to show. Quietly.
 * @param onOpenChooseWord a vocabulary analysis reached this destination; word choice comes first.
 */
fun EntryProviderScope<NavKey>.draftEntries(
    onSaved: (String) -> Unit,
    onAlreadySaved: () -> Unit,
    onExpiredWithEvent: (eventRemoved: Boolean) -> Unit,
    onLeft: () -> Unit,
    onOpenChooseWord: () -> Unit,
) {
    entry<Draft> {
        DraftRoute(
            onSaved = onSaved,
            onAlreadySaved = onAlreadySaved,
            onExpiredWithEvent = onExpiredWithEvent,
            onLeft = onLeft,
            onOpenChooseWord = onOpenChooseWord,
        )
    }
    entry<ChooseWord> { StubScreen(title = "Choose a word", milestone = "M4") }
}
