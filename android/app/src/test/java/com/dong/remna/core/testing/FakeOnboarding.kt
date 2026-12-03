package com.dong.remna.core.testing

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.domain.analysis.SampleKind
import com.dong.remna.core.domain.analysis.ScreenshotSource
import com.dong.remna.core.domain.onboarding.OnboardingMilestone
import com.dong.remna.core.domain.onboarding.OnboardingProgress
import com.dong.remna.core.domain.onboarding.OnboardingRepository
import com.dong.remna.core.domain.onboarding.SampleScreenshots
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Onboarding progress in memory. `OnboardingDataStoreTest` covers the real file. */
class FakeOnboardingRepository(initial: Set<OnboardingMilestone> = emptySet()) : OnboardingRepository {

    override val progress = MutableStateFlow(OnboardingProgress(initial))

    /** Every mark, in order, including repeats. */
    val marked = mutableListOf<OnboardingMilestone>()

    /** When set, [mark] records the call but saves nothing and returns this failure. */
    var markFailure: AppResult.Failure? = null

    override suspend fun mark(milestone: OnboardingMilestone): AppResult<Unit> {
        marked += milestone
        markFailure?.let { return it }
        progress.update { it.copy(reached = it.reached + milestone) }
        return AppResult.Success(Unit)
    }
}

/** Hands back a fixed source per kind, without drawing anything. */
class FakeSampleScreenshots : SampleScreenshots {

    var failure: AppResult.Failure? = null
    val created = mutableListOf<SampleKind>()

    override suspend fun create(kind: SampleKind): AppResult<ScreenshotSource> {
        created += kind
        failure?.let { return it }
        return AppResult.Success(sourceOf(kind))
    }

    companion object {
        fun sourceOf(kind: SampleKind) = ScreenshotSource(
            uri = "file:///cache/samples/${kind.name.lowercase()}.png",
            declaredMimeType = "image/png",
            sample = kind,
        )
    }
}
