package com.dong.remna.feature.onboarding.ui.acquisition

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.analytics.AnalyticsEvent
import com.dong.remna.core.domain.analytics.AnalyticsTracker
import com.dong.remna.core.domain.onboarding.AcquisitionChannel
import com.dong.remna.core.domain.onboarding.MAX_ACQUISITION_NOTE_CHARS
import com.dong.remna.core.domain.onboarding.OnboardingMilestone
import com.dong.remna.core.testing.FakeAcquisitionNoteStore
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.random.Random

class AcquisitionViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val onboarding = FakeOnboardingRepository(setOf(OnboardingMilestone.IntroSeen))
    private val notes = FakeAcquisitionNoteStore()
    private val tracked = mutableListOf<AnalyticsEvent>()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = AcquisitionViewModel(onboarding, notes, AnalyticsTracker { tracked.add(it) })

    private fun channelsSent() = tracked.filter { it.name == "acquisition_answer" }.map { it.parameters["channel"] }

    @Test
    fun `a channel tap sends its value and ends the question`() = runTest {
        val viewModel = viewModel()

        viewModel.onChannel(AcquisitionChannel.TikTok)
        advanceUntilIdle()

        assertEquals(listOf("tiktok"), channelsSent())
        assertEquals(listOf(OnboardingMilestone.AcquisitionAsked), onboarding.marked)
        assertTrue(notes.saved.isEmpty())
    }

    @Test
    fun `Skip sends skipped and ends the question`() = runTest {
        val viewModel = viewModel()

        viewModel.onSkip()
        advanceUntilIdle()

        assertEquals(listOf("skipped"), channelsSent())
        assertEquals(listOf(OnboardingMilestone.AcquisitionAsked), onboarding.marked)
    }

    @Test
    fun `Other opens the text field and does not end the question yet`() = runTest {
        val viewModel = viewModel()

        viewModel.onChannel(AcquisitionChannel.Other)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.otherOpen)
        assertTrue(tracked.isEmpty())
        assertTrue(onboarding.marked.isEmpty())
    }

    @Test
    fun `Other with text saves the trimmed text and sends only the channel`() = runTest {
        val viewModel = viewModel()

        viewModel.onChannel(AcquisitionChannel.Other)
        viewModel.onNoteChanged("  a newsletter  ")
        viewModel.onOtherSubmitted()
        advanceUntilIdle()

        assertEquals(listOf("a newsletter"), notes.saved)
        assertEquals(listOf("other"), channelsSent())
        // No typed text in Analytics.
        assertFalse(tracked.any { event -> event.parameters.values.any { it.contains("newsletter") } })
        assertEquals(listOf(OnboardingMilestone.AcquisitionAsked), onboarding.marked)
    }

    @Test
    fun `Other with blank text saves nothing`() = runTest {
        val viewModel = viewModel()

        viewModel.onChannel(AcquisitionChannel.Other)
        viewModel.onNoteChanged("   ")
        viewModel.onOtherSubmitted()
        advanceUntilIdle()

        assertTrue(notes.saved.isEmpty())
        assertEquals(listOf("other"), channelsSent())
        assertEquals(listOf(OnboardingMilestone.AcquisitionAsked), onboarding.marked)
    }

    @Test
    fun `the text is cut to the limit`() = runTest {
        val viewModel = viewModel()

        viewModel.onNoteChanged("x".repeat(MAX_ACQUISITION_NOTE_CHARS + 50))

        assertEquals(MAX_ACQUISITION_NOTE_CHARS, viewModel.uiState.value.note.length)
    }

    /** A fast double tap must not send two answers. */
    @Test
    fun `only the first answer counts`() = runTest {
        val viewModel = viewModel()

        viewModel.onChannel(AcquisitionChannel.Google)
        viewModel.onChannel(AcquisitionChannel.Friend)
        viewModel.onSkip()
        advanceUntilIdle()

        assertEquals(listOf("google"), channelsSent())
        assertEquals(listOf(OnboardingMilestone.AcquisitionAsked), onboarding.marked)
    }

    /** A failed write keeps the screen. The user must be able to tap again, not be stuck. */
    @Test
    fun `a failed mark unlocks the screen so a second tap works`() = runTest {
        onboarding.markFailure = AppResult.Failure(DomainError.Unknown(java.io.IOException("disk full")))
        val viewModel = viewModel()

        viewModel.onChannel(AcquisitionChannel.Google)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.done)

        onboarding.markFailure = null
        viewModel.onSkip()
        advanceUntilIdle()

        assertEquals(listOf("google", "skipped"), channelsSent())
        assertTrue(onboarding.progress.value.acquisitionAsked)
    }

    @Test
    fun `the order is shuffled, every channel shows once, and Other is last`() {
        val orders = (1..20).map { shuffledChannels(Random(it)) }

        orders.forEach { order ->
            assertEquals(AcquisitionChannel.entries.toSet(), order.toSet())
            assertEquals(AcquisitionChannel.entries.size, order.size)
            assertEquals(AcquisitionChannel.Other, order.last())
        }
        assertTrue(orders.map { it.first() }.toSet().size > 1)
    }
}
