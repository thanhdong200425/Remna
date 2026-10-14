package com.dong.remna.feature.intake.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.feature.intake.ui.preview.PreviewEvent
import com.dong.remna.feature.intake.ui.preview.PreviewRoute
import kotlinx.serialization.Serializable

/**
 * `app/preview.tsx` — confirm before anything is uploaded.
 *
 * `app/handle-share.tsx` gets no destination of its own. A share intent is resolved in
 * `MainActivity` and lands straight here, so the redirect screen and `+native-intent.ts` disappear
 * with the migration (PLAN.md → "Screen inventory").
 */
@Serializable
data object Preview : NavKey

fun EntryProviderScope<NavKey>.intakeEntries(
    onOpenDraft: (AnalysisKind) -> Unit,
    onOpenSavedItem: (PreviewEvent.OpenSavedItem) -> Unit,
    onGoHome: () -> Unit,
    onChooseAnotherScreenshot: () -> Unit,
    onSampleFinished: (saved: Boolean, demoSteps: Int) -> Unit,
    onScanLimitReached: () -> Unit,
) {
    entry<Preview> {
        PreviewRoute(
            onOpenDraft = onOpenDraft,
            onOpenSavedItem = onOpenSavedItem,
            onGoHome = onGoHome,
            onChooseAnotherScreenshot = onChooseAnotherScreenshot,
            onSampleFinished = onSampleFinished,
            onScanLimitReached = onScanLimitReached,
        )
    }
}
