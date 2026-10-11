package com.dong.remna.feature.onboarding.ui.samples

import app.cash.turbine.test
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.analysis.SampleKind
import com.dong.remna.core.domain.onboarding.OnboardingMilestone
import com.dong.remna.core.testing.FakeOnboardingRepository
import com.dong.remna.core.testing.FakeSampleScreenshots
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SamplePickerViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val samples = FakeSampleScreenshots()
    private val onboarding = FakeOnboardingRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `choosing a sample hands its screenshot to intake and closes the picker`() = runTest {
        val viewModel = SamplePickerViewModel(samples, onboarding)

        viewModel.events.test {
            viewModel.onSampleChosen(SampleKind.Word)
            advanceUntilIdle()
            assertEquals(SamplePickerEvent.StartSample(FakeSampleScreenshots.sourceOf(SampleKind.Word)), awaitItem())
        }
        assertEquals(listOf(OnboardingMilestone.SamplePickerDone), onboarding.marked)
        assertNull(viewModel.uiState.value.preparing)
    }

    @Test
    fun `the sample source carries its kind`() = runTest {
        val viewModel = SamplePickerViewModel(samples, onboarding)

        viewModel.events.test {
            viewModel.onSampleChosen(SampleKind.Event)
            advanceUntilIdle()
            val event = awaitItem() as SamplePickerEvent.StartSample
            assertEquals(SampleKind.Event, event.source.sample)
        }
    }

    /** A second tap while the first sample is being drawn must not start a second flow. */
    @Test
    fun `a second tap while preparing is ignored`() = runTest {
        val viewModel = SamplePickerViewModel(samples, onboarding)

        viewModel.onSampleChosen(SampleKind.Event)
        viewModel.onSampleChosen(SampleKind.Word)
        advanceUntilIdle()

        assertEquals(listOf(SampleKind.Event), samples.created)
    }

    @Test
    fun `a sample that cannot be drawn stays on the picker and says so`() = runTest {
        samples.failure = AppResult.Failure(DomainError.Unknown(IllegalStateException("disk full")))
        val viewModel = SamplePickerViewModel(samples, onboarding)

        viewModel.onSampleChosen(SampleKind.Event)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.error is DomainError.Unknown)
        assertNull(viewModel.uiState.value.preparing)
        assertTrue(onboarding.marked.isEmpty())
    }

    @Test
    fun `skip closes the picker`() = runTest {
        val viewModel = SamplePickerViewModel(samples, onboarding)

        viewModel.events.test {
            viewModel.onSkip()
            advanceUntilIdle()
            assertEquals(SamplePickerEvent.Skipped, awaitItem())
        }
        assertEquals(listOf(OnboardingMilestone.SamplePickerDone), onboarding.marked)
    }
}
