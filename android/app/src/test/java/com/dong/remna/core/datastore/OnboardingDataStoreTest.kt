package com.dong.remna.core.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.domain.analytics.AnalyticsEvent
import com.dong.remna.core.domain.analytics.AnalyticsTracker
import com.dong.remna.core.domain.onboarding.OnboardingMilestone
import com.dong.remna.core.domain.onboarding.OnboardingProgress
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class OnboardingDataStoreTest {
    private val tracked = mutableListOf<AnalyticsEvent>()
    private val analytics = AnalyticsTracker { tracked.add(it) }

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `concurrent marks emit one milestone event after persistence`() = runTest {
        val store = store()
        List(5) { async { store.mark(OnboardingMilestone.SampleTried) } }.awaitAll()
        assertEquals(setOf(OnboardingMilestone.SampleTried), store.progress.first().reached)
        assertEquals(listOf("onboarding_milestone"), tracked.map { it.name })
    }

    @Test
    fun `a new install has reached nothing`() = runTest {
        assertEquals(OnboardingProgress(), store().progress.first())
    }

    @Test
    fun `a marked milestone is read back`() = runTest {
        val store = store()

        assertEquals(AppResult.Success(Unit), store.mark(OnboardingMilestone.SampleTried))

        assertEquals(setOf(OnboardingMilestone.SampleTried), store.progress.first().reached)
    }

    /** Idempotent: a second mark changes nothing and does not fail. */
    @Test
    fun `marking twice keeps one milestone`() = runTest {
        val store = store()

        store.mark(OnboardingMilestone.SamplePickerDone)
        store.mark(OnboardingMilestone.SamplePickerDone)

        assertEquals(setOf(OnboardingMilestone.SamplePickerDone), store.progress.first().reached)
        assertEquals(listOf("onboarding_milestone"), tracked.map { it.name })
    }

    /** One key per milestone, so two marks never overwrite each other. */
    @Test
    fun `milestones add up`() = runTest {
        val store = store()

        store.mark(OnboardingMilestone.SamplePickerDone)
        store.mark(OnboardingMilestone.SharedFromAnotherApp)

        assertEquals(
            setOf(OnboardingMilestone.SamplePickerDone, OnboardingMilestone.SharedFromAnotherApp),
            store.progress.first().reached,
        )
    }

    /**
     * Each milestone has a key of its own. Two milestones on one key would be read as one, and the
     * second onboarding screen would never show.
     */
    @Test
    fun `every milestone is stored on its own`() = runTest {
        val store = store()

        OnboardingMilestone.entries.forEach { milestone ->
            store.mark(milestone)
            assertEquals(OnboardingMilestone.entries.takeWhile { it != milestone } + milestone, store.reachedInOrder())
        }
    }

    /** The file is shared with the selected calendar id. Neither may erase the other. */
    @Test
    fun `onboarding and the selected calendar share the file without clashing`() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { temporaryFolder.newFile("remna_preferences.preferences_pb") },
        )
        val onboarding = OnboardingDataStore(dataStore)
        val calendar = SelectedCalendarDataStore(dataStore)

        calendar.write("7")
        onboarding.mark(OnboardingMilestone.SampleTried)
        calendar.clear()

        assertEquals(setOf(OnboardingMilestone.SampleTried), onboarding.progress.first().reached)
        assertNull(calendar.read())
    }

    private suspend fun OnboardingDataStore.reachedInOrder(): List<OnboardingMilestone> {
        val reached = progress.first().reached
        return OnboardingMilestone.entries.filter { it in reached }
    }

    private fun TestScope.store() = OnboardingDataStore(
        PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { temporaryFolder.newFile("remna_preferences.preferences_pb") },
        ),
        analytics = analytics,
    )
}
