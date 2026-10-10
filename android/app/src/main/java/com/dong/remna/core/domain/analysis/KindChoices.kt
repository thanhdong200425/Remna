package com.dong.remna.core.domain.analysis

/**
 * What the kind chips on a draft offer.
 *
 * [chips] are the kinds one tap away: the model saw them in the screenshot, or the user extracted
 * them before. [more] is every other kind this app version has, behind the "More" chip; choosing one
 * of those asks the model, which may find nothing.
 */
data class KindChoices(val current: AnalysisKind, val chips: List<AnalysisKind>, val more: List<AnalysisKind>)

fun kindChoicesOf(analysis: DraftAnalysis): KindChoices {
    val chips = analysis.alternativeKinds.distinct().filter { it != analysis.kind }
    return KindChoices(
        current = analysis.kind,
        chips = chips,
        more = AnalysisKind.entries.filter { it != analysis.kind && it !in chips },
    )
}
