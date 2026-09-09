package com.dong.remna.core.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.domain.analysis.DraftAnalysis
import com.dong.remna.core.domain.analysis.PendingFinalization
import com.dong.remna.core.domain.analysis.PendingScreenshot
import com.dong.remna.core.domain.analysis.PersistedFlow
import com.dong.remna.core.domain.analysis.ScreenshotMimeType
import com.dong.remna.core.domain.analysis.VocabularySelection
import com.dong.remna.core.domain.calendar.CalendarDraft
import com.dong.remna.core.domain.vocabulary.VocabularyCard
import com.dong.remna.core.domain.vocabulary.VocabularyDraft
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * The store runs against a real `PreferenceDataStore` over a temporary file rather than a fake:
 * what is being asserted is that a flow survives being written to disk and read back, which a fake
 * map would assert nothing about.
 */
class AnalysisFlowDataStoreTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val screenshot = PendingScreenshot(
        uri = "file:///cache/remna/a.png",
        name = "a.png",
        mimeType = ScreenshotMimeType.Jpeg,
        idempotencyKey = "550e8400-e29b-41d4-a716-446655440000",
    )

    private val calendarAnalysis = DraftAnalysis.Calendar(
        analysisId = "analysis-1",
        expiresAt = "2026-09-07T00:00:00.000Z",
        draft = CalendarDraft(title = "Team planning", startDate = "2026-09-07", timeZone = "Asia/Ho_Chi_Minh"),
    )

    private val finalization = PendingFinalization(
        analysisId = "analysis-1",
        androidCalendarId = "cal-1",
        androidEventId = "event-1",
    )

    @Test
    fun `an untouched store reads as the empty flow`() = runTest {
        assertEquals(emptyFlow, store().read())
    }

    @Test
    fun `a calendar flow survives a write and a read`() = runTest {
        val store = store()
        val flow = PersistedFlow(
            pendingScreenshot = screenshot,
            analysis = calendarAnalysis,
            pendingFinalization = finalization,
        )

        assertEquals(AppResult.Success(Unit), store.write(flow))

        assertEquals(flow, store.read())
    }

    /**
     * The crash-safety invariant, at the level this class can assert it: `write` does not return
     * until the value is durable, so a caller that awaits it can be sure the pending Android event
     * is recorded before it goes on to finalize.
     */
    @Test
    fun `write is complete by the time it returns`() = runTest {
        val store = store()

        store.write(PersistedFlow(analysis = calendarAnalysis, pendingFinalization = finalization))

        assertEquals(finalization, store.flow.first().pendingFinalization)
    }

    /** Normalizing on the way in is what keeps the file itself honest, not just what callers see. */
    @Test
    fun `a vocabulary flow cannot be written with a pending finalization`() = runTest {
        val store = store()

        store.write(
            PersistedFlow(
                analysis = DraftAnalysis.Vocabulary(
                    analysisId = "analysis-2",
                    expiresAt = "2026-09-07T00:00:00.000Z",
                    draft = VocabularyDraft(sourceSentence = "Her skepticism was well earned."),
                ),
                vocabularySelection = VocabularySelection(
                    selectedTerm = "skepticism",
                    card = VocabularyCard(term = "skepticism", definition = "An attitude of doubting."),
                ),
                pendingFinalization = finalization,
            ),
        )

        val stored = store.read()
        assertNull(stored.pendingFinalization)
        assertEquals("skepticism", stored.vocabularySelection?.selectedTerm)
    }

    @Test
    fun `clear returns to the empty flow`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = screenshot))

        assertEquals(AppResult.Success(Unit), store.clear())

        assertEquals(emptyFlow, store.read())
    }

    private fun TestScope.store() = AnalysisFlowDataStore(
        PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { temporaryFolder.newFile("analysis_flow.preferences_pb") },
        ),
    )
}
