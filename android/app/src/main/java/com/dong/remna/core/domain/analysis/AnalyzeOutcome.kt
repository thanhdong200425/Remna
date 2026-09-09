package com.dong.remna.core.domain.analysis

/**
 * What `POST /analyses` answered, in the app's own words.
 *
 * The wire discriminator is `outcome`: `"draft"` when the screenshot produced something to review,
 * `"existing_item"` when the very same bytes were analyzed and confirmed before and the backend
 * handed back the saved item instead.
 *
 * [ExistingItem] keeps only the id, not the item itself, and that is deliberate. The Expo screen
 * routes to `/calendar-item/{id}` and lets the detail screen fetch, because a saved item is only
 * displayable with a **fresh** screenshot access token and the token in this response would already
 * be spent by the time the screen mounted. M3's detail screens do the same fetch, so carrying the
 * body here would buy nothing and go stale.
 */
sealed interface AnalyzeOutcome {
    data class Draft(val analysis: DraftAnalysis) : AnalyzeOutcome

    data class ExistingItem(val kind: AnalysisKind, val itemId: String) : AnalyzeOutcome
}
