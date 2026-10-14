package com.dong.remna.core.domain.analysis

/**
 * How far a stored flow got, which is the same question as "which screen does Resume open?".
 *
 * PLAN.md → "Restore on launch" states the rules: no analysis goes to Preview, a calendar analysis
 * goes to the draft form, and a vocabulary analysis goes to the review card when a word has already
 * been chosen and to word choice when it has not.
 *
 * The two vocabulary answers are separate values rather than one `Draft`, because the Compose app
 * gives the review card its own destination (PLAN.md → the divergence list).
 *
 * It lives in `domain` rather than in the navigation layer because it is a fact about the flow, not
 * about the back stack — the same three-way answer decides where [AnalyzeOutcome.Draft] routes to
 * straight after an analysis, and it is worth asserting in a JVM test.
 */
enum class ResumePoint {
    /** Nothing in flight. The Resume affordance is hidden. */
    None,

    /** A staged screenshot that has not been analyzed. */
    Preview,

    /** A calendar draft waiting to be reviewed and confirmed. */
    Draft,

    /** A vocabulary analysis whose word has not been picked yet. */
    ChooseWord,

    /** A vocabulary analysis whose card is waiting to be reviewed and saved. */
    ReviewWord,

    /** A place draft waiting to be reviewed and saved. */
    ReviewPlace,

    /** A contact draft waiting to be reviewed and saved. */
    ReviewContact,

    /** A task draft waiting to be reviewed and saved. */
    ReviewTask,

    /** A reminder draft waiting to be reviewed and saved. */
    ReviewReminder,

    /** A note draft waiting to be reviewed and saved. */
    ReviewNote,

    /** A switch to another kind that has no clear answer yet. Resume sends the same request again. */
    SwitchKind,
}

fun resumePointOf(flow: PersistedFlow): ResumePoint {
    val analysis = flow.analysis
    return when {
        // Checked first: until the switch has an answer, the app does not know which kind the
        // server holds, so no draft screen can be trusted.
        analysis != null && flow.pendingKindSwitch != null -> ResumePoint.SwitchKind

        // No `else` here: a new kind of draft does not compile until it has its own branch. With
        // an `else`, a draft of a new kind would open Preview again and nothing would warn.
        analysis != null -> when (analysis) {
            is DraftAnalysis.Calendar -> ResumePoint.Draft

            is DraftAnalysis.Vocabulary ->
                if (flow.vocabularySelection != null) ResumePoint.ReviewWord else ResumePoint.ChooseWord

            is DraftAnalysis.Place -> ResumePoint.ReviewPlace

            is DraftAnalysis.Contact -> ResumePoint.ReviewContact

            is DraftAnalysis.Task -> ResumePoint.ReviewTask

            is DraftAnalysis.Reminder -> ResumePoint.ReviewReminder

            is DraftAnalysis.Note -> ResumePoint.ReviewNote
        }

        flow.pendingScreenshot != null -> ResumePoint.Preview

        else -> ResumePoint.None
    }
}
