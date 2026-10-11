package com.dong.remna.feature.onboarding.ui

import com.dong.remna.core.domain.onboarding.OnboardingMilestone
import com.dong.remna.core.testing.FakeOnboardingRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class OnboardingViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeOnboardingRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    /** Null is what keeps the roots blank, instead of flashing Home before the sample picker. */
    @Test
    fun `progress is unknown until the first read`() = runTest {
        val viewModel = OnboardingViewModel(repository)

        assertNull(viewModel.progress.value)

        advanceUntilIdle()
        assertEquals(false, viewModel.progress.value?.samplePickerDone)
        assertEquals(false, viewModel.progress.value?.introSeen)
    }

    @Test
    fun `a shared screenshot ticks the share step and closes the sample picker`() = runTest {
        val viewModel = OnboardingViewModel(repository)

        viewModel.onShareReceived()
        advanceUntilIdle()

        val reached = viewModel.progress.value?.reached.orEmpty()
        assertTrue(OnboardingMilestone.SharedFromAnotherApp in reached)
        assertTrue(OnboardingMilestone.SamplePickerDone in reached)
        // The intro is not closed here. A session closes it, and a share alone is not a session.
        assertFalse(OnboardingMilestone.IntroSeen in reached)
    }
}
