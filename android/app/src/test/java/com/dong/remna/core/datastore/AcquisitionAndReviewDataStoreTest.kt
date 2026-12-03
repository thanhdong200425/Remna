package com.dong.remna.core.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.dong.remna.core.domain.analytics.AnalyticsTracker
import com.dong.remna.core.domain.onboarding.OnboardingMilestone
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The "Other" text and the review flag share `remna_preferences` with the onboarding progress. */
class AcquisitionAndReviewDataStoreTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `the note, the review flag and the onboarding progress do not clash`() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { temporaryFolder.newFile("remna_preferences.preferences_pb") },
        )
        val notes = AcquisitionNoteDataStore(dataStore)
        val review = ReviewPromptDataStore(dataStore)
        val onboarding = OnboardingDataStore(dataStore, analytics = AnalyticsTracker { })

        assertNull(notes.pendingNote.first())
        assertFalse(review.requested.first())

        notes.save("a podcast")
        onboarding.mark(OnboardingMilestone.AcquisitionAsked)
        review.markRequested()

        assertEquals("a podcast", notes.pendingNote.first())
        assertTrue(review.requested.first())
        assertTrue(onboarding.progress.first().acquisitionAsked)

        notes.clear()

        assertNull(notes.pendingNote.first())
        assertTrue(review.requested.first())
        assertTrue(onboarding.progress.first().acquisitionAsked)
    }
}
