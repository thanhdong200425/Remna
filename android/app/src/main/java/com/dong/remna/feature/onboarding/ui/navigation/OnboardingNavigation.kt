package com.dong.remna.feature.onboarding.ui.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.dong.remna.core.domain.analysis.ScreenshotSource
import com.dong.remna.feature.onboarding.ui.samples.SamplePickerRoute
import com.dong.remna.feature.onboarding.ui.shareguide.ShareGuideRoute
import kotlinx.serialization.Serializable

/**
 * "Try it with a sample": the first screen after the first sign-in, or the "Try a sample" row of
 * the Home checklist.
 *
 * @param fromChecklist opened from Home: Back instead of Skip.
 */
@Serializable
data class SamplePicker(val fromChecklist: Boolean = false) : NavKey

/**
 * How the sample demo before the share guide ended.
 *
 * @param saved the sample was saved (true) or discarded (false).
 * @param steps the number of steps of that demo: three for the event sample, four for the word
 *   sample. The share guide is the last one.
 */
@Serializable
data class DemoResult(val saved: Boolean, val steps: Int)

/**
 * How to share a screenshot to Remnas from another app.
 *
 * @param demo set when the screen ends a sample demo. Null when it is opened from the Home
 *   checklist.
 */
@Serializable
data class ShareGuide(val demo: DemoResult? = null) : NavKey

/**
 * The intro pages are not here. They show before Sign in, and this back stack exists only for a
 * signed-in user. See `RemnaSessionGate`.
 *
 * @param onStartSample the sample screenshot is drawn. Hand it to intake, like a shared screenshot.
 * @param onSamplePickerSkipped Skip on the sample picker, or Back on the first run.
 * @param onShareGuideDone Got it, Close or Back on the share guide.
 */
fun EntryProviderScope<NavKey>.onboardingEntries(
    onStartSample: (ScreenshotSource) -> Unit,
    onSamplePickerSkipped: () -> Unit,
    onShareGuideDone: () -> Unit,
    onBack: () -> Unit,
) {
    entry<SamplePicker> { key ->
        SamplePickerRoute(
            fromChecklist = key.fromChecklist,
            onStartSample = onStartSample,
            onSkipped = onSamplePickerSkipped,
            onBack = onBack,
        )
    }
    entry<ShareGuide> { key ->
        ShareGuideRoute(demo = key.demo, onDone = onShareGuideDone)
    }
}
