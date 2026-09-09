package com.dong.remna.core.data.analysis

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.datastore.AnalysisFlowDataStore
import com.dong.remna.core.datastore.emptyFlow
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.analysis.AnalyzeOutcome
import com.dong.remna.core.domain.analysis.DraftAnalysis
import com.dong.remna.core.domain.analysis.PendingScreenshot
import com.dong.remna.core.domain.analysis.PersistedFlow
import com.dong.remna.core.domain.analysis.ScreenshotMimeType
import com.dong.remna.core.domain.analysis.ScreenshotSource
import com.dong.remna.core.domain.analysis.isNothingToExtract
import com.dong.remna.core.domain.calendar.CalendarDraft
import com.dong.remna.core.testing.FakeConnectivityChecker
import com.dong.remna.core.testing.FakeRemnaApi
import com.dong.remna.core.testing.FakeScreenshotCache
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/**
 * The analysis flow's state machine, asserted against a real DataStore over a temporary file.
 *
 * The store is real rather than faked for the same reason it is in `AnalysisFlowDataStoreTest`:
 * what is under test is what survives a write, and a fake map would prove nothing about that.
 * Everything with an Android or a network dependency is a hand-written fake.
 */
class DefaultAnalysisFlowRepositoryTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val api = FakeRemnaApi()
    private val connectivity = FakeConnectivityChecker()
    private lateinit var cache: FakeScreenshotCache

    private val staged = PendingScreenshot(
        uri = "file:///cache/screenshots/staged.png",
        name = "staged.png",
        mimeType = ScreenshotMimeType.Png,
        idempotencyKey = "11111111-1111-4111-8111-111111111111",
    )

    private val existingAnalysis = DraftAnalysis.Calendar(
        analysisId = "an_old",
        expiresAt = "2026-09-10T00:00:00.000Z",
        draft = CalendarDraft(title = "Old", timeZone = "UTC"),
    )

    private val calendarDraftResponse = AnalyzeResponseDto(
        outcome = "draft",
        kind = "calendar",
        analysisId = "an_new",
        expiresAt = "2026-09-10T00:00:00.000Z",
        draft = Json.parseToJsonElement(
            """{ "title": "Team planning", "timeZone": "Asia/Ho_Chi_Minh" }""",
        ) as kotlinx.serialization.json.JsonObject,
    )

    private val existingItemResponse = AnalyzeResponseDto(
        outcome = "existing_item",
        kind = "calendar",
        reused = true,
        item = SavedItemRefDto(id = "cal_9"),
    )

    // --- setPendingScreenshot -------------------------------------------------------------------

    @Test
    fun `a first screenshot becomes the whole flow`() = runTest {
        val store = store()
        val repository = repository(store)

        val result = repository.setPendingScreenshot(ScreenshotSource("content://media/1", "image/png"))

        assertEquals(AppResult.Success(Unit), result)
        assertEquals(PersistedFlow(pendingScreenshot = staged), store.read())
        assertTrue(api.cancelledAnalysisIds.isEmpty())
    }

    @Test
    fun `replacing a screenshot cancels the old draft and deletes the old file`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = oldScreenshot(), analysis = existingAnalysis))
        val repository = repository(store)

        repository.setPendingScreenshot(ScreenshotSource("content://media/2"))

        assertEquals(listOf("an_old"), api.cancelledAnalysisIds)
        assertEquals(listOf("file:///cache/screenshots/old.png"), cache.deleted)
        assertEquals(PersistedFlow(pendingScreenshot = staged), store.read())
    }

    /**
     * The ordering decision in `setPendingScreenshot`: staging happens before anything is thrown
     * away. A file Remna cannot read costs the user a message, never the draft they already had.
     */
    @Test
    fun `a screenshot that cannot be staged leaves the previous flow untouched`() = runTest {
        val store = store()
        val before = PersistedFlow(pendingScreenshot = oldScreenshot(), analysis = existingAnalysis)
        store.write(before)
        val repository = repository(store)
        cache.failStaging(DomainError.UnsupportedScreenshotType)

        val result = repository.setPendingScreenshot(ScreenshotSource("content://media/3", "image/gif"))

        assertEquals(AppResult.Failure(DomainError.UnsupportedScreenshotType), result)
        assertEquals(before, store.read())
        assertTrue(api.cancelledAnalysisIds.isEmpty())
        assertTrue(cache.deleted.isEmpty())
    }

    // --- analyze --------------------------------------------------------------------------------

    @Test
    fun `a draft outcome is stored beside the screenshot that produced it`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged))
        val repository = repository(store)
        api.analyzeResponse = calendarDraftResponse

        val result = repository.analyze()

        val outcome = (result as AppResult.Success).data as AnalyzeOutcome.Draft
        assertEquals("an_new", outcome.analysis.analysisId)
        val stored = store.read()
        assertEquals(staged, stored.pendingScreenshot)
        assertEquals("an_new", stored.analysis?.analysisId)
        assertTrue(cache.deleted.isEmpty())
    }

    @Test
    fun `the idempotency key and the context ride along with the upload`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged))
        val repository = repository(store)
        api.analyzeResponse = calendarDraftResponse

        repository.analyze()

        assertEquals(staged.idempotencyKey, api.lastIdempotencyKey)
        // The clock is pinned, so this is the exact text the backend's zod schema has to accept.
        assertTrue(api.lastContext!!.contains(""""now":"2026-09-09T03:15:30.123Z""""))
        assertTrue(api.lastContext!!.contains(""""timeZone":"Asia/Ho_Chi_Minh""""))
    }

    /**
     * Identical bytes analyzed and confirmed before: there is nothing left to review, so the flow
     * is emptied and the staged copy goes with it rather than lingering in the cache.
     */
    @Test
    fun `an existing item clears the flow and deletes the staged file`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged))
        val repository = repository(store)
        api.analyzeResponse = existingItemResponse

        val result = repository.analyze()

        assertEquals(
            AnalyzeOutcome.ExistingItem(AnalysisKind.Calendar, "cal_9"),
            (result as AppResult.Success).data,
        )
        assertEquals(emptyFlow, store.read())
        assertEquals(listOf(staged.uri), cache.deleted)
    }

    @Test
    fun `an unsupported screenshot keeps the flow so the screen can explain it`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged))
        val repository = repository(store)
        api.analyzeFailure = FakeRemnaApi.httpError(
            status = 422,
            body = """{"code":"UNSUPPORTED_SCREENSHOT","message":"No event or word here."}""",
        )

        val result = repository.analyze()

        val error = (result as AppResult.Failure).error
        assertTrue(error.isNothingToExtract)
        assertEquals("No event or word here.", (error as DomainError.Api).message)
        assertNotNull(store.read().pendingScreenshot)
    }

    @Test
    fun `a dead backend is reported as unreachable, not as being offline`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged))
        val repository = repository(store)
        connectivity.online = true
        api.analyzeFailure = java.io.IOException("Connection refused")

        val result = repository.analyze()

        assertEquals(AppResult.Failure(DomainError.Unreachable), result)
    }

    @Test
    fun `no internet is reported as offline`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged))
        val repository = repository(store)
        connectivity.online = false
        api.analyzeFailure = java.io.IOException("Network is unreachable")

        assertEquals(AppResult.Failure(DomainError.Network), repository.analyze())
    }

    /** Android may reclaim the cache directory at any moment, including mid-flow. */
    @Test
    fun `a staged file that has vanished fails before anything is uploaded`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged))
        val repository = repository(store)
        cache.fileExists = false

        assertEquals(AppResult.Failure(DomainError.ScreenshotCopyFailed), repository.analyze())
        assertEquals(0, api.analyzeCalls)
    }

    @Test
    fun `analyzing with no screenshot fails instead of uploading nothing`() = runTest {
        val repository = repository(store())

        assertTrue(repository.analyze() is AppResult.Failure)
        assertEquals(0, api.analyzeCalls)
    }

    // --- reject ---------------------------------------------------------------------------------

    @Test
    fun `reject cancels the draft, deletes the file and empties the flow`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged, analysis = existingAnalysis))
        val repository = repository(store)

        assertEquals(AppResult.Success(Unit), repository.reject())

        assertEquals(listOf("an_old"), api.cancelledAnalysisIds)
        assertEquals(listOf(staged.uri), cache.deleted)
        assertEquals(emptyFlow, store.read())
    }

    /**
     * A failed cancel must not strand the user in front of work they have already rejected. The
     * server purges an unconfirmed draft within 24 hours by itself, so giving up costs a row that
     * expires on its own.
     */
    @Test
    fun `reject still empties the flow when the server refuses the cancel`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged, analysis = existingAnalysis))
        val repository = repository(store)
        api.cancelFailure = FakeRemnaApi.httpError(
            status = 409,
            body = """{"code":"ITEM_ALREADY_CONFIRMED","message":"Delete the saved item instead."}""",
        )

        assertEquals(AppResult.Success(Unit), repository.reject())

        assertEquals(emptyFlow, store.read())
        assertEquals(listOf(staged.uri), cache.deleted)
    }

    @Test
    fun `rejecting a flow that was never analyzed calls no endpoint`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged))
        val repository = repository(store)

        repository.reject()

        assertTrue(api.cancelledAnalysisIds.isEmpty())
        assertFalse(store.read().pendingScreenshot != null)
        assertNull(store.read().analysis)
    }

    // --- helpers --------------------------------------------------------------------------------

    private fun oldScreenshot() = staged.copy(
        uri = "file:///cache/screenshots/old.png",
        name = "old.png",
        idempotencyKey = "22222222-2222-4222-8222-222222222222",
    )

    private fun TestScope.store() = AnalysisFlowDataStore(
        PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { temporaryFolder.newFile("analysis_flow.preferences_pb") },
        ),
    )

    private fun TestScope.repository(store: AnalysisFlowDataStore): DefaultAnalysisFlowRepository {
        val upload = File(temporaryFolder.root, "upload.png").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        cache = FakeScreenshotCache(backingFile = upload)
        return DefaultAnalysisFlowRepository(
            analyzeApi = api,
            api = api,
            dataStore = store,
            screenshots = cache,
            contextFactory = AnalysisContextFactory(FIXED_CLOCK),
            connectivity = connectivity,
            json = Json {
                ignoreUnknownKeys = true
                explicitNulls = false
                coerceInputValues = true
            },
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )
    }

    private companion object {
        val FIXED_CLOCK: Clock = Clock.fixed(
            Instant.parse("2026-09-09T03:15:30.123Z"),
            ZoneId.of("Asia/Ho_Chi_Minh"),
        )
    }
}
