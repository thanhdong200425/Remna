package com.dong.remna.feature.draft.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.dong.remna.navigation.StubScreen
import kotlinx.serialization.Serializable

/** `app/draft.tsx` — the calendar card or the vocabulary card, chosen by `analysis.kind`. */
@Serializable
data object Draft : NavKey

/** `app/choose-word.tsx` — vocabulary only. */
@Serializable
data object ChooseWord : NavKey

fun EntryProviderScope<NavKey>.draftEntries() {
    entry<Draft> { StubScreen(title = "Draft", milestone = "M2") }
    entry<ChooseWord> { StubScreen(title = "Choose a word", milestone = "M4") }
}
