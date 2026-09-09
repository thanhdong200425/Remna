package com.dong.remna.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.analysis.ResumePoint
import com.dong.remna.core.domain.analysis.ScreenshotSource
import com.dong.remna.feature.draft.ui.navigation.ChooseWord
import com.dong.remna.feature.draft.ui.navigation.Draft
import com.dong.remna.feature.draft.ui.navigation.draftEntries
import com.dong.remna.feature.intake.ui.IntakeDialogs
import com.dong.remna.feature.intake.ui.IntakeEvent
import com.dong.remna.feature.intake.ui.IntakeViewModel
import com.dong.remna.feature.intake.ui.navigation.Preview
import com.dong.remna.feature.intake.ui.navigation.intakeEntries
import com.dong.remna.feature.intake.ui.preview.PreviewEvent
import com.dong.remna.feature.intake.ui.rememberScreenshotPicker
import com.dong.remna.feature.library.ui.navigation.CalendarItemDetail
import com.dong.remna.feature.library.ui.navigation.Home
import com.dong.remna.feature.library.ui.navigation.Library
import com.dong.remna.feature.library.ui.navigation.VocabularyItemDetail
import com.dong.remna.feature.library.ui.navigation.libraryEntries

/**
 * The app's one back stack, and the one file allowed to know how features connect to each other.
 *
 * Every destination in PLAN.md's screen inventory is declared from M0, so a milestone that builds a
 * screen only has to replace its entry — no destination is introduced later, and none can go missing
 * at run time, because `entryProvider` fails on an unhandled key.
 *
 * There is no start-destination decision to make: Remna has no authentication and no onboarding, so
 * [Home] is always where a cold start lands, and a share intent pushes [Preview] on top of it.
 *
 * Intake is hosted here rather than on a screen because a screenshot can arrive with no screen of
 * Remna's own on display — a cold start from the Share Sheet — and the question it may have to ask
 * (throw away the draft?) has to be answered before anything is discarded.
 *
 * @param sharedScreenshot the oldest unhandled Share Sheet payload, or null.
 * @param onSharedScreenshotHandled called once [sharedScreenshot] has been passed to intake, so the
 *   Activity can drop it and offer the next one.
 */
@Composable
fun RemnaNavDisplay(
    modifier: Modifier = Modifier,
    sharedScreenshot: ScreenshotSource? = null,
    onSharedScreenshotHandled: () -> Unit = {},
) {
    val backStack = rememberNavBackStack(Home)
    // Scoped to the Activity, not to a nav entry: it outlives every screen it can be triggered from.
    val intakeViewModel: IntakeViewModel = hiltViewModel()
    val intakeState by intakeViewModel.uiState.collectAsStateWithLifecycle()
    val chooseScreenshot = rememberScreenshotPicker(onPicked = intakeViewModel::onScreenshotChosen)

    LaunchedEffect(sharedScreenshot) {
        val source = sharedScreenshot ?: return@LaunchedEffect
        intakeViewModel.onScreenshotChosen(source)
        onSharedScreenshotHandled()
    }

    LaunchedEffect(intakeViewModel) {
        intakeViewModel.events.collect { event ->
            when (event) {
                // Not `add`: a second share while Preview is showing must replace that Preview, or
                // Back would walk through screenshots the user has already replaced.
                IntakeEvent.OpenPreview -> backStack.replaceTop(Preview)
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        NavDisplay(
            backStack = backStack,
            modifier = Modifier.fillMaxSize(),
            onBack = { backStack.removeLastOrNull() },
            // Only these two are public API in Nav3 1.1.6 — the scene-setup decorator is internal and
            // NavDisplay installs it itself, so listing it here does not compile.
            // rememberViewModelStoreNavEntryDecorator scopes each screen's ViewModel to its nav entry,
            // so it is cleared on pop rather than living as long as the Activity.
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = entryProvider<NavKey> {
                libraryEntries(
                    // Search is Library with its search field focused (`/library?focus=search` in
                    // Expo). The focus argument arrives with the screen, in M3.
                    onSearchClick = { backStack.add(Library) },
                    onLibraryClick = { backStack.add(Library) },
                    onChooseScreenshotClick = chooseScreenshot,
                    onResumeClick = { resumePoint -> backStack.add(resumePoint.destination()) },
                )
                intakeEntries(
                    onOpenDraft = { backStack.replaceTop(Draft) },
                    onOpenChooseWord = { backStack.replaceTop(ChooseWord) },
                    onOpenSavedItem = { event -> backStack.replaceTop(event.destination()) },
                    onGoHome = { backStack.popToHome() },
                    onChooseAnotherScreenshot = chooseScreenshot,
                )
                draftEntries()
            },
        )

        IntakeDialogs(
            uiState = intakeState,
            onConfirmReplace = intakeViewModel::confirmReplace,
            onDismissReplace = intakeViewModel::dismissReplace,
            onDismissError = intakeViewModel::dismissError,
        )
    }
}

/**
 * PLAN.md's restore rules, turned into destinations. [ResumePoint.None] cannot reach here — Home
 * hides the affordance — but a `when` that answers every case is cheaper than a crash if it ever
 * does.
 */
private fun ResumePoint.destination(): NavKey = when (this) {
    ResumePoint.Draft -> Draft
    ResumePoint.ChooseWord -> ChooseWord
    ResumePoint.Preview, ResumePoint.None -> Preview
}

private fun PreviewEvent.OpenSavedItem.destination(): NavKey = when (kind) {
    AnalysisKind.Calendar -> CalendarItemDetail(itemId)
    AnalysisKind.Vocabulary -> VocabularyItemDetail(itemId)
}

/**
 * `router.replace` in Expo Router terms: swap the screen showing instead of stacking on top of it.
 *
 * Preview uses it for everything it navigates to, because once a screenshot has been analyzed there
 * is nothing to go back to — Back from the draft belongs at Home, not at a preview of an upload
 * that has already happened.
 */
private fun NavBackStack<NavKey>.replaceTop(destination: NavKey) {
    if (isNotEmpty() && last() != Home) removeAt(lastIndex)
    add(destination)
}

/** Cancelling anywhere in the flow ends at Home, with nothing of the flow left behind it. */
private fun NavBackStack<NavKey>.popToHome() {
    while (size > 1) removeAt(lastIndex)
}
