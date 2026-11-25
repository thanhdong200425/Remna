package com.dong.remna.feature.onboarding.ui.demo

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.analysis.SampleKind
import com.dong.remna.core.domain.language.AppLanguage
import com.dong.remna.core.domain.onboarding.OnboardingMilestone
import com.dong.remna.core.testing.FakeAppLanguageRepository
import com.dong.remna.core.testing.FakeOnboardingRepository
import com.dong.remna.core.testing.FakeSampleScreenshots
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class SampleDemoViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val samples = FakeSampleScreenshots()
    private val onboarding = FakeOnboardingRepository(setOf(OnboardingMilestone.IntroSeen))
    private val languages = FakeAppLanguageRepository()
    private val clock = Clock.fixed(Instant.parse("2026-11-25T03:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = SampleDemoViewModel(samples, onboarding, languages, clock)

    @Test
    fun `a chosen sample is read for a moment, then its example result shows`() = runTest {
        val viewModel = viewModel()

        viewModel.onSampleChosen(SampleKind.Word)
        runCurrent()
        assertTrue(viewModel.uiState.value.reading)
        assertEquals(FakeSampleScreenshots.sourceOf(SampleKind.Word).uri, viewModel.uiState.value.screenshotUri)
        assertNull(viewModel.uiState.value.result)

        advanceTimeBy(SampleDemoViewModel.READING_MILLIS + 1)
        runCurrent()
        val result = viewModel.uiState.value.result as SampleDemoResult.Word
        assertEquals("skepticism", result.word)
        assertEquals(false, viewModel.uiState.value.reading)
    }

    /** The checklist row "Try a sample" is done, but the demo stays until the user leaves it. */
    @Test
    fun `the result marks SampleTried and does not end the demo`() = runTest {
        val viewModel = viewModel()

        viewModel.onSampleChosen(SampleKind.Event)
        advanceUntilIdle()

        assertEquals(listOf(OnboardingMilestone.SampleTried), onboarding.marked)
    }

    @Test
    fun `the event result follows the app language`() = runTest {
        languages.language = AppLanguage.Vietnamese
        val viewModel = viewModel()

        viewModel.onSampleChosen(SampleKind.Event)
        advanceUntilIdle()

        val result = viewModel.uiState.value.result as SampleDemoResult.Event
        assertEquals("Thứ Bảy, 5/12", result.date)
    }

    @Test
    fun `Try it with your screenshot ends the demo`() = runTest {
        val viewModel = viewModel()
        viewModel.onSampleChosen(SampleKind.Event)
        advanceUntilIdle()

        viewModel.onTryOwnScreenshot()
        advanceUntilIdle()

        assertEquals(
            listOf(OnboardingMilestone.SampleTried, OnboardingMilestone.SamplePickerDone),
            onboarding.marked,
        )
    }

    @Test
    fun `Skip ends the demo without SampleTried`() = runTest {
        val viewModel = viewModel()

        viewModel.onSkip()
        advanceUntilIdle()

        assertEquals(listOf(OnboardingMilestone.SamplePickerDone), onboarding.marked)
    }

    /** Skip while Remnas reads must not mark SampleTried a moment later. */
    @Test
    fun `Skip while reading stops the demo`() = runTest {
        val viewModel = viewModel()
        viewModel.onSampleChosen(SampleKind.Word)
        runCurrent()

        viewModel.onSkip()
        advanceUntilIdle()

        assertEquals(listOf(OnboardingMilestone.SamplePickerDone), onboarding.marked)
        assertNull(viewModel.uiState.value.result)
    }

    @Test
    fun `Back from the result shows the two samples again`() = runTest {
        val viewModel = viewModel()
        viewModel.onSampleChosen(SampleKind.Word)
        advanceUntilIdle()

        viewModel.onBackToSamples()
        viewModel.onSampleChosen(SampleKind.Event)
        advanceUntilIdle()

        assertEquals(listOf(SampleKind.Word, SampleKind.Event), samples.created)
        assertTrue(viewModel.uiState.value.result is SampleDemoResult.Event)
    }

    @Test
    fun `a second tap while preparing is ignored`() = runTest {
        val viewModel = viewModel()

        viewModel.onSampleChosen(SampleKind.Event)
        viewModel.onSampleChosen(SampleKind.Word)
        advanceUntilIdle()

        assertEquals(listOf(SampleKind.Event), samples.created)
    }

    @Test
    fun `a sample that cannot be drawn stays on the picker and says so`() = runTest {
        samples.failure = AppResult.Failure(DomainError.Unknown(IllegalStateException("disk full")))
        val viewModel = viewModel()

        viewModel.onSampleChosen(SampleKind.Event)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.error is DomainError.Unknown)
        assertNull(viewModel.uiState.value.screenshotUri)
        assertNull(viewModel.uiState.value.preparing)
        assertEquals(emptyList<OnboardingMilestone>(), onboarding.marked)
    }
}
