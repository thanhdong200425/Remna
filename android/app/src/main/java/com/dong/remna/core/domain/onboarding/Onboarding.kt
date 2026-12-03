package com.dong.remna.core.domain.onboarding

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.domain.analysis.SampleKind
import com.dong.remna.core.domain.analysis.ScreenshotSource
import kotlinx.coroutines.flow.Flow

/**
 * One thing the user has done on the way to using Remnas on their own.
 *
 * Each milestone is a flag that only goes from false to true. Nothing resets it, so writing it
 * twice is safe.
 */
enum class OnboardingMilestone {
    /**
     * The three intro pages before Sign in were closed, with Get started or Skip. Also set when a
     * session starts, so a user who signs out never sees the intro on this phone again.
     */
    IntroSeen,

    /**
     * The first-run sample step was closed: the demo before Sign in (since 2026-11-25) was left
     * with "Try it with your screenshot" or Skip, or the sample picker after Sign in on an older
     * install had a sample chosen or skipped.
     */
    SamplePickerDone,

    /**
     * A sample flow ended with Save or Discard, or the demo before Sign in showed its result.
     * Skip does not count.
     */
    SampleTried,

    /** The "share from any app" guide was closed. */
    ShareGuideSeen,

    /** A screenshot arrived through the Android Share Sheet. */
    SharedFromAnotherApp,

    /** A flow that was not a sample was saved: a real event or word. */
    SavedOwnItem,

    /** The user hid the checklist on Home. */
    ChecklistHidden,

    /**
     * The "Where did you hear about Remnas?" question after the intro was answered or skipped
     * (vc11, 2026-12-03). It shows one time, on a new install only.
     */
    AcquisitionAsked,
}

/** The three rows of the Home checklist, in the order they show. */
enum class ChecklistStep(val milestone: OnboardingMilestone) {
    TrySample(OnboardingMilestone.SampleTried),
    ShareScreenshot(OnboardingMilestone.SharedFromAnotherApp),
    SaveOwnItem(OnboardingMilestone.SavedOwnItem),
}

/** Every milestone reached so far. Empty on a first launch. */
data class OnboardingProgress(val reached: Set<OnboardingMilestone> = emptySet()) {

    fun has(milestone: OnboardingMilestone): Boolean = milestone in reached

    val introSeen: Boolean get() = has(OnboardingMilestone.IntroSeen)

    val samplePickerDone: Boolean get() = has(OnboardingMilestone.SamplePickerDone)

    val acquisitionAsked: Boolean get() = has(OnboardingMilestone.AcquisitionAsked)

    val doneSteps: Set<ChecklistStep> get() = ChecklistStep.entries.filterTo(mutableSetOf()) { has(it.milestone) }

    /** The checklist stays until the user hides it or every step is done. */
    val showChecklist: Boolean
        get() = !has(OnboardingMilestone.ChecklistHidden) && doneSteps.size < ChecklistStep.entries.size
}

/**
 * Onboarding progress on this device.
 *
 * It is saved once per install, and it does not follow the account (user decision, 2026-10-11).
 * Sign out does not reset it: a user who signs in again does not see the sample picker or a
 * finished checklist again. A second account on the same phone also does not see them. A reinstall
 * starts the onboarding again.
 */
interface OnboardingRepository {

    /** Re-emitted on every write. */
    val progress: Flow<OnboardingProgress>

    /** Records [milestone]. Idempotent: a milestone already reached stays reached. */
    suspend fun mark(milestone: OnboardingMilestone): AppResult<Unit>
}

/**
 * Makes the synthetic screenshot for a sample.
 *
 * The images are drawn by the app, never taken from a real phone: `CLAUDE.md` does not allow real
 * screenshots in development or demos. The event sample is drawn with a date in the near future, so
 * saving it does not put an event in the past into the user's calendar.
 */
interface SampleScreenshots {
    /** A source with [ScreenshotSource.sample] set to [kind], ready for intake. */
    suspend fun create(kind: SampleKind): AppResult<ScreenshotSource>
}
