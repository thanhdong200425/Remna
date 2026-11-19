package com.dong.remna.core.data.analysis

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.datastore.AnalysisFlowDataStore
import com.dong.remna.core.datastore.emptyFlow
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.analysis.AnalyzeOutcome
import com.dong.remna.core.domain.analysis.DraftAnalysis
import com.dong.remna.core.domain.analysis.PendingFinalization
import com.dong.remna.core.domain.analysis.PendingScreenshot
import com.dong.remna.core.domain.analysis.PersistedFlow
import com.dong.remna.core.domain.analysis.SampleKind
import com.dong.remna.core.domain.analysis.ScreenshotMimeType
import com.dong.remna.core.domain.analysis.ScreenshotSource
import com.dong.remna.core.domain.analysis.VocabularySelection
import com.dong.remna.core.domain.analysis.isAnalysisGone
import com.dong.remna.core.domain.analysis.isKindNotFound
import com.dong.remna.core.domain.analysis.isNothingToExtract
import com.dong.remna.core.domain.analysis.isScanLimitReached
import com.dong.remna.core.domain.analytics.AnalyticsEvent
import com.dong.remna.core.domain.analytics.AnalyticsTracker
import com.dong.remna.core.domain.calendar.CalendarDraft
import com.dong.remna.core.domain.calendar.ConfirmOutcome
import com.dong.remna.core.domain.calendar.PruneResult
import com.dong.remna.core.domain.contact.ContactCard
import com.dong.remna.core.domain.contact.ContactDraft
import com.dong.remna.core.domain.language.AppLanguage
import com.dong.remna.core.domain.note.NoteDraft
import com.dong.remna.core.domain.place.PlaceCard
import com.dong.remna.core.domain.place.PlaceDraft
import com.dong.remna.core.domain.reminder.ReminderCard
import com.dong.remna.core.domain.reminder.ReminderDraft
import com.dong.remna.core.domain.task.TaskCard
import com.dong.remna.core.domain.task.TaskDraft
import com.dong.remna.core.domain.vocabulary.CandidateOrigin
import com.dong.remna.core.domain.vocabulary.VocabularyCandidate
import com.dong.remna.core.domain.vocabulary.VocabularyCard
import com.dong.remna.core.domain.vocabulary.VocabularyDraft
import com.dong.remna.core.testing.FakeAndroidCalendars
import com.dong.remna.core.testing.FakeAppLanguageRepository
import com.dong.remna.core.testing.FakeConnectivityChecker
import com.dong.remna.core.testing.FakeRemnaApi
import com.dong.remna.core.testing.FakeScreenshotCache
import com.dong.remna.core.testing.FakeUsageRepository
import com.dong.remna.core.testing.TestJournal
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
    private val tracked = mutableListOf<AnalyticsEvent>()
    private val analytics = AnalyticsTracker { tracked.add(it) }

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val journal = TestJournal()
    private val api = FakeRemnaApi(journal)
    private val connectivity = FakeConnectivityChecker()
    private val calendars = FakeAndroidCalendars(journal)
    private val usage = FakeUsageRepository()
    private val languages = FakeAppLanguageRepository()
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

    /** Expired against FIXED_CLOCK, which sits at 2026-09-09T03:15:30Z. */
    private val expiredAnalysis = existingAnalysis.copy(expiresAt = "2026-09-08T00:00:00.000Z")

    /** A flow interrupted between creating the event and finalizing it — what Resume picks up. */
    private val resumedFlow = PersistedFlow(
        pendingScreenshot = staged,
        analysis = existingAnalysis,
        pendingFinalization = PendingFinalization(
            analysisId = "an_old",
            androidCalendarId = "3",
            androidEventId = "event-77",
        ),
    )

    /** The draft as the user left it on screen, deliberately unlike the stored one. */
    private val editedDraft = CalendarDraft(
        title = "Team planning",
        startDate = "2026-09-02",
        startTime = "09:30",
        endDate = "2026-09-02",
        endTime = "10:30",
        timeZone = "Asia/Ho_Chi_Minh",
        reminderMinutesBeforeStart = 30,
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

    private val skepticism = VocabularyCandidate(
        card = VocabularyCard(term = "skepticism", definition = "An attitude of doubt.", partOfSpeech = "noun"),
        surfaceForm = "skepticism",
        origin = CandidateOrigin.Detected,
    )

    private val skepticismDto = VocabularyCandidateDto(
        term = "skepticism",
        surfaceForm = "skepticism",
        definition = "An attitude of doubt.",
        partOfSpeech = "noun",
    )

    private val quorumDto = VocabularyCandidateDto(
        term = "quorum",
        surfaceForm = "quorum",
        definition = "The least number of people needed.",
        origin = CandidateOrigin.Typed,
    )

    private val vocabularyAnalysis = DraftAnalysis.Vocabulary(
        analysisId = "an_voc",
        expiresAt = "2026-09-10T00:00:00.000Z",
        draft = VocabularyDraft(sourceSentence = VOCABULARY_SENTENCE, candidates = listOf(skepticism)),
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

    // --- onboarding samples ---------------------------------------------------------------------

    @Test
    fun `a sample screenshot marks the flow as a sample`() = runTest {
        val store = store()
        val repository = repository(store)

        repository.setPendingScreenshot(
            ScreenshotSource("file:///cache/samples/event.png", "image/png", sample = SampleKind.Event),
        )

        assertEquals(PersistedFlow(pendingScreenshot = staged, sample = SampleKind.Event), store.read())
    }

    /** The sample kind belongs to the flow, so replacing a sample with a real screenshot drops it. */
    @Test
    fun `a real screenshot after a sample is not a sample`() = runTest {
        val store = store()
        store.write(
            PersistedFlow(pendingScreenshot = oldScreenshot(), analysis = existingAnalysis, sample = SampleKind.Event),
        )
        val repository = repository(store)

        repository.setPendingScreenshot(ScreenshotSource("content://media/2"))

        assertEquals(PersistedFlow(pendingScreenshot = staged), store.read())
    }

    @Test
    fun `the sample kind survives the analyze`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged, sample = SampleKind.Event))
        val repository = repository(store)
        api.analyzeResponse = calendarDraftResponse

        repository.analyze()

        val stored = store.read()
        assertEquals("an_new", stored.analysis?.analysisId)
        assertEquals(SampleKind.Event, stored.sample)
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
        assertEquals(listOf("analysis_started", "analysis_completed"), tracked.map { it.name })
        assertEquals(mapOf("kind" to "calendar", "outcome" to "draft"), tracked.last().parameters)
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

    /** The AI writes the text it makes up in the app language. */
    @Test
    fun `the context and the word selection carry the app language`() = runTest {
        languages.language = AppLanguage.Vietnamese
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged))
        val repository = repository(store)
        api.analyzeResponse = calendarDraftResponse

        repository.analyze()
        assertTrue(api.lastContext, api.lastContext!!.contains(""""language":"vi""""))

        store.write(PersistedFlow(analysis = vocabularyAnalysis))
        repository.submitTerm("quorum")
        assertEquals(listOf("vi"), api.selectedTermLanguages)
    }

    // --- scan limit -----------------------------------------------------------------------------

    /**
     * The server counts no scan for an onboarding sample, and it cannot know a sample from its
     * bytes. So the app must say it in the context.
     */
    @Test
    fun `a sample says so in the context, and a real screenshot does not`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged, sample = SampleKind.Event))
        val repository = repository(store)
        api.analyzeResponse = calendarDraftResponse

        repository.analyze()
        assertTrue(api.lastContext, api.lastContext!!.contains(""""sample":true"""))

        store.write(PersistedFlow(pendingScreenshot = staged))
        repository.analyze()
        assertFalse(api.lastContext, api.lastContext!!.contains("sample"))
    }

    @Test
    fun `the usage is loaded again after an analysis that the server answered`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged))
        val repository = repository(store)
        api.analyzeResponse = calendarDraftResponse

        repository.analyze()

        assertEquals(1, usage.refreshCalls)
    }

    /** The limit sheet opens right after this answer, and it shows the numbers of the usage. */
    @Test
    fun `a blocked analysis loads the usage again and keeps the screenshot`() = runTest {
        val store = store()
        val before = PersistedFlow(pendingScreenshot = staged)
        store.write(before)
        val repository = repository(store)
        api.analyzeFailure = FakeRemnaApi.httpError(
            429,
            """{"code":"SCAN_LIMIT_REACHED","message":"You used all scans of this week."}""",
        )

        val result = repository.analyze()

        assertTrue((result as AppResult.Failure).error.isScanLimitReached)
        assertEquals(1, usage.refreshCalls)
        assertEquals(before, store.read())
        assertTrue(cache.deleted.isEmpty())
    }

    /** With no answer the server is not reachable, so a second request would only add a wait. */
    @Test
    fun `an analysis with no answer does not load the usage`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged))
        val repository = repository(store)
        api.analyzeFailure = java.io.IOException("connection reset")

        repository.analyze()

        assertEquals(0, usage.refreshCalls)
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
        assertEquals(listOf("analysis_started", "analysis_failed"), tracked.map { it.name })
        assertEquals("screenshot_copy_failed", tracked.last().parameters["error_code"])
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

    // --- confirmCalendar ------------------------------------------------------------------------

    @Test
    fun `confirmCalendar reserves, creates the event, finalizes and empties the flow`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged, analysis = existingAnalysis))
        val repository = repository(store)

        val result = repository.confirmCalendar(calendarId = "1", draft = editedDraft)

        assertEquals(AppResult.Success(ConfirmOutcome.Saved("item-1")), result)
        assertTrue(
            journal.all().toString(),
            journal.happenedInOrder("reserveCalendar", "createEvent") &&
                journal.happenedInOrder("createEvent", "finalizeCalendar"),
        )
        assertEquals(emptyFlow, store.read())
        assertEquals(listOf(staged.uri), cache.deleted)
    }

    /** The draft on screen is the one that counts, not the one the model first produced. */
    @Test
    fun `confirmCalendar reserves the edited draft, not the stored one`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged, analysis = existingAnalysis))
        val repository = repository(store)

        repository.confirmCalendar(calendarId = "1", draft = editedDraft)

        val sent = api.reservedDrafts.single()
        assertEquals("Team planning", sent.title)
        assertEquals("Asia/Ho_Chi_Minh", sent.timeZone)
        assertEquals(30, sent.reminderMinutesBeforeStart)
    }

    /**
     * The event is built from the instants the server resolved, never from the wall-clock strings.
     * 09:30 in Asia/Ho_Chi_Minh is 02:30 UTC, and that is the number the calendar has to store.
     */
    @Test
    fun `confirmCalendar builds the event from the server's instants`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged, analysis = existingAnalysis))
        val repository = repository(store)

        repository.confirmCalendar(calendarId = "2", draft = editedDraft)

        val (calendarId, event) = calendars.createdEvents.single()
        assertEquals("2", calendarId)
        assertEquals(Instant.parse(FakeRemnaApi.RESERVED_START_AT).toEpochMilli(), event.startAtEpochMillis)
        assertEquals(Instant.parse(FakeRemnaApi.RESERVED_END_AT).toEpochMilli(), event.endAtEpochMillis)
        assertEquals("Asia/Ho_Chi_Minh", event.timeZone)
        assertEquals(30, event.reminderMinutesBeforeStart)
    }

    /** Zero means a reminder at the start time. It must not be mistaken for "no reminder". */
    @Test
    fun `confirmCalendar carries a zero reminder through to the event`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged, analysis = existingAnalysis))
        val repository = repository(store)

        repository.confirmCalendar(calendarId = "1", draft = editedDraft.copy(reminderMinutesBeforeStart = 0))

        assertEquals(0, calendars.createdEvents.single().second.reminderMinutesBeforeStart)
    }

    /** The pending finalization has to be on disk before finalize is allowed to run. */
    @Test
    fun `confirmCalendar persists the pending finalization before finalizing`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged, analysis = existingAnalysis))
        val repository = repository(store)
        api.finalizeFailure = java.io.IOException("connection reset")

        repository.confirmCalendar(calendarId = "1", draft = editedDraft)

        val pending = store.read().pendingFinalization
        assertNotNull(pending)
        assertEquals("an_old", pending?.analysisId)
        assertEquals("1", pending?.androidCalendarId)
        assertEquals("event-1", pending?.androidEventId)
    }

    /**
     * The crash-safety invariant, and the single most important assertion in this file. A flow that
     * already holds a pending finalization has an event on the device; reserving and inserting again
     * would give the user two of the same appointment.
     */
    @Test
    fun `confirmCalendar on a resumed flow creates no second event`() = runTest {
        val store = store()
        store.write(resumedFlow)
        val repository = repository(store)

        val result = repository.confirmCalendar(calendarId = "1", draft = editedDraft)

        assertEquals(AppResult.Success(ConfirmOutcome.Saved("item-1")), result)
        assertTrue(calendars.createdEvents.isEmpty())
        assertTrue(api.reservedDrafts.isEmpty())
        assertEquals(listOf("event-77"), api.finalizedBodies.map { it.androidEventId })
        assertEquals(emptyFlow, store.read())
    }

    /** A retry has to go to the calendar and event the first attempt actually used. */
    @Test
    fun `confirmCalendar on a resumed flow finalizes the stored ids, not the chosen ones`() = runTest {
        val store = store()
        store.write(resumedFlow)
        val repository = repository(store)

        repository.confirmCalendar(calendarId = "9", draft = editedDraft)

        val body = api.finalizedBodies.single()
        assertEquals("3", body.androidCalendarId)
        assertEquals("event-77", body.androidEventId)
    }

    /** Almost every finalize failure is worth retrying, so the flow must survive it intact. */
    @Test
    fun `a failed finalize keeps the flow so the user can retry`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged, analysis = existingAnalysis))
        val repository = repository(store)
        api.finalizeFailure = java.io.IOException("connection reset")

        val result = repository.confirmCalendar(calendarId = "1", draft = editedDraft)

        assertTrue(result is AppResult.Failure)
        assertNotNull(store.read().pendingFinalization)
        assertTrue(calendars.deletedEventIds.isEmpty())
        assertTrue(cache.deleted.isEmpty())
    }

    /**
     * The one finalize failure that is not worth retrying: the draft expired while a real event was
     * already in the user's calendar. Retrying could never succeed, so the event is removed and the
     * flow cleared — and the caller is handed the one error that is meant to be reported, not retried.
     */
    @Test
    fun `a finalize on an expired analysis deletes the orphaned event and clears the flow`() = runTest {
        val store = store()
        store.write(resumedFlow)
        val repository = repository(store)
        api.finalizeFailure = FakeRemnaApi.httpError(
            status = 404,
            body = """{"code":"ANALYSIS_NOT_FOUND","message":"Draft was not found or has expired."}""",
        )

        val result = repository.confirmCalendar(calendarId = "1", draft = editedDraft)

        assertEquals(AppResult.Failure(DomainError.DraftExpiredWithEvent), result)
        assertEquals(listOf("event-77"), calendars.deletedEventIds)
        assertEquals(emptyFlow, store.read())
        assertEquals(listOf(staged.uri), cache.deleted)
    }

    /**
     * The same moment with the delete refused — a calendar permission that has gone since the event
     * was created. The flow is still cleared, because its draft no longer exists on the server, so
     * this is the last moment anything knows the event's id. The caller gets the error that asks the
     * user to remove the event, rather than the one claiming Remna already did.
     */
    @Test
    fun `a finalize on an expired analysis reports an event it could not delete`() = runTest {
        val store = store()
        store.write(resumedFlow)
        val repository = repository(store)
        api.finalizeFailure = FakeRemnaApi.httpError(
            status = 404,
            body = """{"code":"ANALYSIS_NOT_FOUND","message":"Draft was not found or has expired."}""",
        )
        calendars.deleteResult = AppResult.Failure(DomainError.CalendarPermissionRequired)

        val result = repository.confirmCalendar(calendarId = "1", draft = editedDraft)

        assertEquals(AppResult.Failure(DomainError.DraftExpiredEventLeft), result)
        assertEquals(emptyFlow, store.read())
    }

    /**
     * The same analysis can be confirmed from the Expo app on this phone — both share one backend.
     * Nothing was created here, so there is nothing to undo; the flow just stops carrying finished work.
     */
    @Test
    fun `confirmCalendar reports an analysis that was already saved elsewhere`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged, analysis = existingAnalysis))
        val repository = repository(store)
        api.reserveResponse = CalendarReserveResponseDto(
            outcome = "existing_item",
            item = SavedItemRefDto(id = "item-42"),
        )

        val result = repository.confirmCalendar(calendarId = "1", draft = editedDraft)

        assertEquals(AppResult.Success(ConfirmOutcome.AlreadySaved("item-42")), result)
        assertTrue(calendars.createdEvents.isEmpty())
        assertEquals(emptyFlow, store.read())
    }

    /** A rejected draft must leave no event and no trace — the user still has work to fix. */
    @Test
    fun `a failed reservation creates nothing and keeps the flow`() = runTest {
        val store = store()
        val before = PersistedFlow(pendingScreenshot = staged, analysis = existingAnalysis)
        store.write(before)
        val repository = repository(store)
        api.reserveFailure = FakeRemnaApi.httpError(
            status = 422,
            body = """{"code":"INVALID_CALENDAR_DRAFT","message":"Review the highlighted calendar fields.",""" +
                """"fieldErrors":{"startDate":"Start date is required."}}""",
        )

        val result = repository.confirmCalendar(calendarId = "1", draft = editedDraft)

        assertTrue(result is AppResult.Failure)
        assertEquals(
            mapOf("startDate" to "Start date is required."),
            ((result as AppResult.Failure).error as DomainError.Api).fieldErrors,
        )
        assertTrue(calendars.createdEvents.isEmpty())
        assertEquals(before, store.read())
    }

    @Test
    fun `a failed event insert leaves no pending finalization behind`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged, analysis = existingAnalysis))
        val repository = repository(store)
        calendars.createResult = AppResult.Failure(DomainError.CalendarWriteFailed)

        val result = repository.confirmCalendar(calendarId = "1", draft = editedDraft)

        assertEquals(AppResult.Failure(DomainError.CalendarWriteFailed), result)
        assertNull(store.read().pendingFinalization)
        assertTrue(api.finalizedBodies.isEmpty())
    }

    @Test
    fun `confirmCalendar refuses a flow with no calendar draft`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged))
        val repository = repository(store)

        assertTrue(repository.confirmCalendar(calendarId = "1", draft = editedDraft) is AppResult.Failure)
        assertTrue(api.reservedDrafts.isEmpty())
    }

    // --- discarding an event that already exists -------------------------------------------------

    /**
     * The ordering that keeps an event from being stranded: its id lives only inside the flow being
     * torn down, so it has to be deleted before anything else starts erasing that flow.
     */
    @Test
    fun `reject deletes the Android event before cancelling the draft`() = runTest {
        val store = store()
        store.write(resumedFlow)
        val repository = repository(store)

        assertEquals(AppResult.Success(Unit), repository.reject())

        assertTrue(journal.all().toString(), journal.happenedInOrder("deleteEvent", "cancelAnalysis"))
        assertEquals(listOf("event-77"), calendars.deletedEventIds)
        assertEquals(emptyFlow, store.read())
    }

    /** Replacing the screenshot runs the same teardown, which is what makes replace_body_with_event true. */
    @Test
    fun `a new screenshot deletes the event the old draft had already created`() = runTest {
        val store = store()
        store.write(resumedFlow)
        val repository = repository(store)

        repository.setPendingScreenshot(ScreenshotSource(uri = "content://new.png", declaredMimeType = "image/png"))

        assertEquals(listOf("event-77"), calendars.deletedEventIds)
        assertNull(store.read().pendingFinalization)
    }

    /** The user asked for this draft to go. A calendar that will not cooperate cannot trap them in it. */
    @Test
    fun `reject still empties the flow when the event cannot be deleted`() = runTest {
        val store = store()
        store.write(resumedFlow)
        val repository = repository(store)
        calendars.deleteResult = AppResult.Failure(DomainError.CalendarPermissionRequired)

        assertEquals(AppResult.Success(Unit), repository.reject())

        assertEquals(emptyFlow, store.read())
    }

    // --- discardLocal ---------------------------------------------------------------------------

    /** After sign-out there is no access token, so the server draft is left to expire on its own. */
    @Test
    fun `discardLocal deletes the file and empties the flow without a request`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged, analysis = existingAnalysis))
        val repository = repository(store)

        assertEquals(AppResult.Success(Unit), repository.discardLocal())

        assertEquals(emptyList<String>(), api.cancelledAnalysisIds)
        assertEquals(listOf(staged.uri), cache.deleted)
        assertEquals(emptyFlow, store.read())
    }

    /** Same rule as reject: the id of the event is only in the flow that is deleted here. */
    @Test
    fun `discardLocal deletes the Android event the draft had already created`() = runTest {
        val store = store()
        store.write(resumedFlow)
        val repository = repository(store)

        assertEquals(AppResult.Success(Unit), repository.discardLocal())

        assertEquals(listOf("event-77"), calendars.deletedEventIds)
        assertEquals(emptyList<String>(), api.cancelledAnalysisIds)
        assertEquals(emptyFlow, store.read())
    }

    @Test
    fun `discardLocal on an empty flow does nothing`() = runTest {
        val store = store()
        val repository = repository(store)

        assertEquals(AppResult.Success(Unit), repository.discardLocal())

        assertEquals(emptyList<String>(), calendars.deletedEventIds)
        assertEquals(emptyFlow, store.read())
    }

    // --- pruneExpiredFlow -----------------------------------------------------------------------

    @Test
    fun `prune leaves a draft that has not expired alone`() = runTest {
        val store = store()
        val before = PersistedFlow(pendingScreenshot = staged, analysis = existingAnalysis)
        store.write(before)
        val repository = repository(store)

        assertEquals(AppResult.Success(PruneResult.Nothing), repository.pruneExpiredFlow())
        assertEquals(before, store.read())
    }

    /** Prune runs on every app start. A flow that has not expired must not cost a request. */
    @Test
    fun `prune does not call the server for a pending event that has not expired`() = runTest {
        val store = store()
        store.write(resumedFlow)
        val repository = repository(store)

        assertEquals(AppResult.Success(PruneResult.Nothing), repository.pruneExpiredFlow())
        assertTrue(api.finalizedBodies.isEmpty())
        assertEquals(resumedFlow, store.read())
    }

    @Test
    fun `prune leaves an empty flow alone`() = runTest {
        val store = store()
        val repository = repository(store)

        assertEquals(AppResult.Success(PruneResult.Nothing), repository.pruneExpiredFlow())
    }

    /**
     * Silent on purpose. Nothing of the user's existed — no event, no saved item — so there is
     * nothing to report, and reporting it would only explain an absence they had not noticed.
     */
    @Test
    fun `prune drops an expired draft quietly`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged, analysis = expiredAnalysis))
        val repository = repository(store)

        assertEquals(AppResult.Success(PruneResult.DroppedDraft), repository.pruneExpiredFlow())

        assertEquals(emptyFlow, store.read())
        assertEquals(listOf(staged.uri), cache.deleted)
        assertTrue(calendars.deletedEventIds.isEmpty())
    }

    /**
     * The server has already purged it on its own timer, so a cancel could only ever 404. With no
     * event on the device there is nothing to finalize either.
     */
    @Test
    fun `prune sends no request for an expired draft with no event`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged, analysis = expiredAnalysis))
        val repository = repository(store)

        repository.pruneExpiredFlow()

        assertTrue(api.cancelledAnalysisIds.isEmpty())
        assertTrue(api.finalizedBodies.isEmpty())
    }

    /**
     * The server says the draft is gone, so the event really is an orphan. An event in someone's
     * calendar is theirs. Removing it silently would read as a bug, so the result says so.
     */
    @Test
    fun `prune deletes the event when the server says the draft is gone`() = runTest {
        val store = store()
        store.write(resumedFlow.copy(analysis = expiredAnalysis))
        val repository = repository(store)
        api.finalizeFailure = FakeRemnaApi.httpError(
            status = 404,
            body = """{"code":"ANALYSIS_NOT_FOUND","message":"Draft was not found or has expired."}""",
        )

        assertEquals(AppResult.Success(PruneResult.DeletedOrphanedEvent), repository.pruneExpiredFlow())

        assertEquals(listOf("event-77"), calendars.deletedEventIds)
        assertEquals(emptyFlow, store.read())
    }

    /** A delete the calendar refused has to be reported as such, not as one that went through. */
    @Test
    fun `prune says so when the event could not be deleted`() = runTest {
        val store = store()
        store.write(resumedFlow.copy(analysis = expiredAnalysis))
        val repository = repository(store)
        api.finalizeFailure = FakeRemnaApi.httpError(
            status = 404,
            body = """{"code":"ANALYSIS_NOT_FOUND","message":"Draft was not found or has expired."}""",
        )
        calendars.deleteResult = AppResult.Failure(DomainError.CalendarPermissionRequired)

        assertEquals(AppResult.Success(PruneResult.OrphanedEventLeft), repository.pruneExpiredFlow())

        assertEquals(emptyFlow, store.read())
    }

    /**
     * Finalize worked on the server, but the response never reached the app. The stored expiresAt
     * is old, because the server only removes the expiry when it saves the item. The event belongs
     * to a saved item, so it must stay.
     *
     * FakeRemnaApi answers finalize with an item by default. That is the server's idempotent reply
     * for an analysis that is already saved.
     */
    @Test
    fun `prune keeps the event when the server had already saved the item`() = runTest {
        val store = store()
        store.write(resumedFlow.copy(analysis = expiredAnalysis))
        val repository = repository(store)

        assertEquals(AppResult.Success(PruneResult.FinishedSaving), repository.pruneExpiredFlow())

        assertEquals(listOf("event-77"), api.finalizedBodies.map { it.androidEventId })
        assertTrue(calendars.deletedEventIds.isEmpty())
        assertEquals(emptyFlow, store.read())
        assertEquals(listOf(staged.uri), cache.deleted)
    }

    /** Without an answer from the server, any delete would be a guess. The next app start asks again. */
    @Test
    fun `prune changes nothing when the server cannot be reached`() = runTest {
        val store = store()
        val before = resumedFlow.copy(analysis = expiredAnalysis)
        store.write(before)
        val repository = repository(store)
        connectivity.online = false
        api.finalizeFailure = java.io.IOException("Network is unreachable")

        assertEquals(AppResult.Failure(DomainError.Network), repository.pruneExpiredFlow())

        assertTrue(calendars.deletedEventIds.isEmpty())
        assertTrue(cache.deleted.isEmpty())
        assertEquals(before, store.read())
    }

    /** Throwing work away over a string this code failed to parse would be the wrong trade. */
    @Test
    fun `prune keeps a flow whose expiry it cannot read`() = runTest {
        val store = store()
        val before = PersistedFlow(
            pendingScreenshot = staged,
            analysis = existingAnalysis.copy(expiresAt = "whenever"),
        )
        store.write(before)
        val repository = repository(store)

        assertEquals(AppResult.Success(PruneResult.Nothing), repository.pruneExpiredFlow())
        assertEquals(before, store.read())
    }

    // --- vocabulary -----------------------------------------------------------------------------

    @Test
    fun `selectCandidate stores the term and a copy of its card`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged, analysis = vocabularyAnalysis))
        val repository = repository(store)

        assertEquals(AppResult.Success(Unit), repository.selectCandidate(skepticism))

        val selection = store.read().vocabularySelection
        assertEquals("skepticism", selection?.selectedTerm)
        assertEquals(skepticism.card, selection?.card)
    }

    /** The pointer is frozen on purpose: renaming the term must not lose the candidate it came from. */
    @Test
    fun `updateVocabularyCard keeps selectedTerm after the term is renamed`() = runTest {
        val store = store()
        store.write(
            PersistedFlow(
                analysis = vocabularyAnalysis,
                vocabularySelection = VocabularySelection("skepticism", skepticism.card),
            ),
        )
        val repository = repository(store)

        repository.updateVocabularyCard(skepticism.card.copy(term = "scepticism"))

        val selection = store.read().vocabularySelection
        assertEquals("skepticism", selection?.selectedTerm)
        assertEquals("scepticism", selection?.card?.term)
    }

    @Test
    fun `submitTerm stores the returned draft and selects the typed word`() = runTest {
        val store = store()
        store.write(PersistedFlow(analysis = vocabularyAnalysis))
        api.selectTermResponse = SelectionResponseDto(
            draft = VocabularyDraftDto(
                sourceSentence = VOCABULARY_SENTENCE,
                candidates = listOf(skepticismDto, quorumDto),
                selectedTerm = "quorum",
            ),
        )
        val repository = repository(store)

        assertEquals(AppResult.Success(true), repository.submitTerm("quorum"))

        assertEquals(listOf("quorum"), api.selectedTerms)
        assertEquals(listOf("en"), api.selectedTermLanguages)
        val stored = store.read()
        assertEquals(
            listOf("skepticism", "quorum"),
            (stored.analysis as DraftAnalysis.Vocabulary).draft.candidates.map { it.card.term },
        )
        assertEquals("quorum", stored.vocabularySelection?.selectedTerm)
    }

    @Test
    fun `submitTerm that selects nothing keeps the word the user already chose`() = runTest {
        val store = store()
        store.write(
            PersistedFlow(
                analysis = vocabularyAnalysis,
                vocabularySelection = VocabularySelection("skepticism", skepticism.card),
            ),
        )
        api.selectTermResponse = SelectionResponseDto(
            draft = VocabularyDraftDto(
                sourceSentence = VOCABULARY_SENTENCE,
                candidates = listOf(skepticismDto),
                selectedTerm = null,
            ),
        )
        val repository = repository(store)

        assertEquals(AppResult.Success(false), repository.submitTerm("qqqq"))
        assertEquals("skepticism", store.read().vocabularySelection?.selectedTerm)
    }

    @Test
    fun `a failed submitTerm leaves the flow exactly as it was`() = runTest {
        val store = store()
        val before = PersistedFlow(analysis = vocabularyAnalysis)
        store.write(before)
        api.selectTermFailure = FakeRemnaApi.httpError(
            422,
            """{"code":"TERM_NOT_DEFINABLE","message":"Check the spelling and try again."}""",
        )
        val repository = repository(store)

        val result = repository.submitTerm("qqqq")

        assertTrue(result is AppResult.Failure)
        assertEquals("TERM_NOT_DEFINABLE", ((result as AppResult.Failure).error as DomainError.Api).code)
        assertEquals(before, store.read())
    }

    @Test
    fun `confirmVocabulary saves the card, empties the flow and deletes the cached file`() = runTest {
        val store = store()
        store.write(
            PersistedFlow(
                pendingScreenshot = staged,
                analysis = vocabularyAnalysis,
                vocabularySelection = VocabularySelection("skepticism", skepticism.card),
            ),
        )
        val repository = repository(store)

        val edited = skepticism.card.copy(definition = "A doubting attitude.")
        assertEquals(AppResult.Success("word-1"), repository.confirmVocabulary(edited))
        assertEquals(listOf("item_saved"), tracked.map { it.name })
        assertEquals(mapOf("kind" to "vocabulary"), tracked.single().parameters)

        assertEquals("A doubting attitude.", api.finalizedCards.single().definition)
        assertEquals(emptyFlow, store.read())
        assertEquals(listOf(staged.uri), cache.deleted)
    }

    /** No reservation and nothing on the device, so a failure is simply "try again". */
    @Test
    fun `a failed confirmVocabulary keeps the flow so Save word can be tapped again`() = runTest {
        val store = store()
        val before = PersistedFlow(
            pendingScreenshot = staged,
            analysis = vocabularyAnalysis,
            vocabularySelection = VocabularySelection("skepticism", skepticism.card),
        )
        store.write(before)
        api.finalizeVocabularyFailure = FakeRemnaApi.httpError(
            422,
            """{"code":"INVALID_VOCABULARY_DRAFT","message":"Review the highlighted vocabulary fields."}""",
        )
        val repository = repository(store)

        assertTrue(repository.confirmVocabulary(skepticism.card) is AppResult.Failure)
        assertTrue(tracked.isEmpty())
        assertEquals(before, store.read())
        assertTrue(cache.deleted.isEmpty())
    }

    // --- place ----------------------------------------------------------------------------------

    private val lumen = PlaceCard(name = "Cafe Lumen", address = "12 Hang Bac, Hanoi", note = "Egg coffee")
    private val giang = PlaceCard(name = "Giang Cafe")

    private val placeAnalysis = DraftAnalysis.Place(
        analysisId = "an_place",
        expiresAt = "2026-09-10T00:00:00.000Z",
        alternativeKinds = listOf(AnalysisKind.Calendar),
        draft = PlaceDraft(candidates = listOf(lumen, giang)),
    )

    /** One write holds both: the place on the screen, and what the user typed. */
    @Test
    fun `updatePlaceDraft stores the edits and the chosen candidate`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged, analysis = placeAnalysis))
        val repository = repository(store)

        val edited = placeAnalysis.draft.select(1).withCard(giang.copy(address = "39 Nguyen Huu Huan"))
        assertEquals(AppResult.Success(Unit), repository.updatePlaceDraft(edited))

        val stored = store.read().analysis as DraftAnalysis.Place
        assertEquals(edited, stored.draft)
        assertEquals(giang.copy(address = "39 Nguyen Huu Huan"), stored.draft.card)
        // The rest of the analysis is not touched.
        assertEquals(placeAnalysis.copy(draft = edited), stored)
    }

    /** A look at another place changes nothing the user typed, so a switch must not ask. */
    @Test
    fun `an edit marks the place draft as edited, and choosing another place does not`() = runTest {
        val store = store()
        store.write(PersistedFlow(analysis = placeAnalysis))
        val repository = repository(store)

        repository.updatePlaceDraft(placeAnalysis.draft.select(1))
        assertFalse(store.read().draftEdited)

        repository.updatePlaceDraft(placeAnalysis.draft.select(1).withCard(giang.copy(note = "Go early")))
        assertTrue(store.read().draftEdited)

        // The flag says "the user touched this". Another look does not take it back.
        repository.updatePlaceDraft((store.read().analysis as DraftAnalysis.Place).draft.select(0))
        assertTrue(store.read().draftEdited)
    }

    /** The flow can hold a draft of another kind by then, for example after a switch. */
    @Test
    fun `updatePlaceDraft does nothing when the flow holds no place draft`() = runTest {
        val store = store()
        val before = PersistedFlow(analysis = vocabularyAnalysis)
        store.write(before)
        val repository = repository(store)

        assertEquals(AppResult.Success(Unit), repository.updatePlaceDraft(placeAnalysis.draft))

        assertEquals(before, store.read())
    }

    /** The server needs every key, also a null one, and it gets what the user reviewed. */
    @Test
    fun `confirmPlace sends the reviewed place, empties the flow and deletes the cached file`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged, analysis = placeAnalysis, draftEdited = true))
        val repository = repository(store)

        val reviewed = giang.copy(address = "39 Nguyen Huu Huan")
        assertEquals(AppResult.Success("place-1"), repository.confirmPlace(reviewed))

        assertEquals(
            listOf(PlaceBodyDto(name = "Giang Cafe", address = "39 Nguyen Huu Huan", note = null)),
            api.finalizedPlaces,
        )
        assertEquals(emptyFlow, store.read())
        assertEquals(listOf(staged.uri), cache.deleted)
    }

    @Test
    fun `a failed confirmPlace keeps the flow so Save place can be tapped again`() = runTest {
        val store = store()
        val before = PersistedFlow(pendingScreenshot = staged, analysis = placeAnalysis)
        store.write(before)
        api.finalizePlaceFailure = FakeRemnaApi.httpError(
            422,
            """{"code":"INVALID_PLACE_DRAFT","message":"Review the highlighted place fields."}""",
        )
        val repository = repository(store)

        assertTrue(repository.confirmPlace(lumen) is AppResult.Failure)
        assertEquals(before, store.read())
        assertTrue(cache.deleted.isEmpty())
    }

    @Test
    fun `confirmPlace fails with no request when the flow holds no place draft`() = runTest {
        val store = store()
        store.write(PersistedFlow(analysis = vocabularyAnalysis))
        val repository = repository(store)

        assertTrue(repository.confirmPlace(lumen) is AppResult.Failure)
        assertTrue(api.finalizedPlaces.isEmpty())
    }

    // --- task and reminder ------------------------------------------------------------------------

    private val report = TaskCard(title = "Send the report", dueDate = "2026-10-16")
    private val milk = TaskCard(title = "Buy milk")

    private val taskAnalysis = DraftAnalysis.Task(
        analysisId = "an_task",
        expiresAt = "2026-09-10T00:00:00.000Z",
        draft = TaskDraft(candidates = listOf(report, milk), timeZone = "Asia/Ho_Chi_Minh"),
    )

    private val reminderAnalysis = DraftAnalysis.Reminder(
        analysisId = "an_reminder",
        expiresAt = "2026-09-10T00:00:00.000Z",
        draft = ReminderDraft(
            candidates = listOf(ReminderCard(title = "Call mom", date = "2026-10-12", time = "18:00")),
            timeZone = "Asia/Ho_Chi_Minh",
        ),
    )

    @Test
    fun `an edit marks the task draft as edited, and choosing another task does not`() = runTest {
        val store = store()
        store.write(PersistedFlow(analysis = taskAnalysis))
        val repository = repository(store)

        repository.updateTaskDraft(taskAnalysis.draft.select(1))
        assertFalse(store.read().draftEdited)
        assertEquals(1, (store.read().analysis as DraftAnalysis.Task).draft.selected)

        repository.updateTaskDraft(taskAnalysis.draft.select(1).withCard(milk.copy(note = "Two bottles")))
        assertTrue(store.read().draftEdited)
    }

    /** A task writes nothing to the calendar at Save: "Add to calendar" is a button on the item. */
    @Test
    fun `confirmTask sends the reviewed task, empties the flow and writes no calendar event`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged, analysis = taskAnalysis))
        val repository = repository(store)

        assertEquals(AppResult.Success("task-1"), repository.confirmTask(report.copy(dueTime = "17:00")))

        assertEquals(
            listOf(TaskBodyDto(title = "Send the report", dueDate = "2026-10-16", dueTime = "17:00", note = null)),
            api.finalizedTasks,
        )
        assertEquals(emptyFlow, store.read())
        assertEquals(listOf(staged.uri), cache.deleted)
        assertTrue(calendars.createdEvents.isEmpty())
    }

    @Test
    fun `a failed confirmReminder keeps the flow so Save can be tapped again`() = runTest {
        val store = store()
        val before = PersistedFlow(pendingScreenshot = staged, analysis = reminderAnalysis)
        store.write(before)
        api.finalizeReminderFailure = FakeRemnaApi.httpError(
            422,
            """{"code":"INVALID_REMINDER_DRAFT","message":"Review the highlighted reminder fields."}""",
        )
        val repository = repository(store)

        assertTrue(repository.confirmReminder(reminderAnalysis.draft.card) is AppResult.Failure)
        assertEquals(before, store.read())
        assertTrue(cache.deleted.isEmpty())
    }

    @Test
    fun `confirmReminder sends the reviewed reminder`() = runTest {
        val store = store()
        store.write(PersistedFlow(analysis = reminderAnalysis))
        val repository = repository(store)

        assertEquals(AppResult.Success("reminder-1"), repository.confirmReminder(reminderAnalysis.draft.card))
        assertEquals(
            listOf(ReminderBodyDto(title = "Call mom", date = "2026-10-12", time = "18:00", note = null)),
            api.finalizedReminders,
        )
    }

    @Test
    fun `confirmTask fails with no request when the flow holds no task draft`() = runTest {
        val store = store()
        store.write(PersistedFlow(analysis = reminderAnalysis))
        val repository = repository(store)

        assertTrue(repository.confirmTask(report) is AppResult.Failure)
        assertTrue(api.finalizedTasks.isEmpty())
    }

    /** The server's answer to a switch from the calendar draft to a place draft. */
    private val switchedToPlaceResponse = AnalyzeResponseDto(
        outcome = "draft",
        kind = "place",
        analysisId = "an_old",
        expiresAt = "2026-09-10T00:00:00.000Z",
        draft = Json.parseToJsonElement(
            """{ "candidates": [{ "name": "Pho Garden", "address": "12 Le Loi Street", "note": null }] }""",
        ) as kotlinx.serialization.json.JsonObject,
        alternativeKinds = listOf("calendar"),
    )

    @Test
    fun `a switch to a place stores the place draft of the server`() = runTest {
        val store = store()
        store.write(
            PersistedFlow(
                pendingScreenshot = staged,
                analysis = existingAnalysis,
                pendingKindSwitch = AnalysisKind.Place,
            ),
        )
        api.switchKindResponse = switchedToPlaceResponse
        val repository = repository(store)

        val switched = (repository.switchKind() as AppResult.Success).data as DraftAnalysis.Place

        assertEquals(listOf("place"), api.switchedKinds.map { it.kind })
        assertEquals(PlaceCard(name = "Pho Garden", address = "12 Le Loi Street"), switched.draft.card)
        assertEquals(switched, store.read().analysis)
        assertNull(store.read().pendingKindSwitch)
    }

    // --- note -----------------------------------------------------------------------------------
    // Invented values. The domain is example.com.

    private val oats = NoteDraft(
        title = "Overnight oats",
        text = "½ cup oats\n½ cup milk",
        links = listOf("https://example.com/overnight-oats"),
    )

    private val noteAnalysis = DraftAnalysis.Note(
        analysisId = "an_note",
        expiresAt = "2026-09-10T00:00:00.000Z",
        draft = oats,
    )

    /** A note has one card, so every change of the draft is an edit, and a switch then asks. */
    @Test
    fun `updateNoteDraft stores the edits and marks the draft as edited`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged, analysis = noteAnalysis))
        val repository = repository(store)

        assertEquals(AppResult.Success(Unit), repository.updateNoteDraft(oats))
        assertFalse(store.read().draftEdited)

        val edited = oats.copy(title = "Breakfast", links = listOf("https://example.com/overnight-oats", ""))
        assertEquals(AppResult.Success(Unit), repository.updateNoteDraft(edited))

        assertEquals(noteAnalysis.copy(draft = edited), store.read().analysis)
        assertTrue(store.read().draftEdited)
    }

    @Test
    fun `updateNoteDraft does nothing when the flow holds another kind`() = runTest {
        val store = store()
        val before = PersistedFlow(analysis = placeAnalysis)
        store.write(before)
        val repository = repository(store)

        assertEquals(AppResult.Success(Unit), repository.updateNoteDraft(oats))
        assertEquals(before, store.read())
    }

    /** The rows go as the screen has them. The server drops the empty one and adds `https://`. */
    @Test
    fun `confirmNote sends the reviewed note and empties the flow`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged, analysis = noteAnalysis))
        val repository = repository(store)

        val reviewed = oats.copy(title = null, links = listOf("", "example.org/chia"))
        assertEquals(AppResult.Success("note-1"), repository.confirmNote(reviewed))

        assertEquals(
            listOf(NoteBodyDto(title = null, text = "½ cup oats\n½ cup milk", links = listOf("", "example.org/chia"))),
            api.finalizedNotes,
        )
        assertEquals(emptyFlow, store.read())
        assertEquals(listOf(staged.uri), cache.deleted)
        assertTrue(calendars.createdEvents.isEmpty())
    }

    @Test
    fun `a failed confirmNote keeps the flow so Save can be tapped again`() = runTest {
        val store = store()
        val before = PersistedFlow(pendingScreenshot = staged, analysis = noteAnalysis)
        store.write(before)
        api.finalizeNoteFailure = FakeRemnaApi.httpError(
            422,
            """{"code":"INVALID_NOTE_DRAFT","message":"Review the highlighted note fields."}""",
        )
        val repository = repository(store)

        assertTrue(repository.confirmNote(oats) is AppResult.Failure)
        assertEquals(before, store.read())
        assertTrue(cache.deleted.isEmpty())
    }

    @Test
    fun `confirmNote fails with no request when the flow holds no note draft`() = runTest {
        val store = store()
        store.write(PersistedFlow(analysis = placeAnalysis))
        val repository = repository(store)

        assertTrue(repository.confirmNote(oats) is AppResult.Failure)
        assertTrue(api.finalizedNotes.isEmpty())
    }

    /** "Note" is in the "More" sheet of every draft. The server's answer has no list of candidates. */
    @Test
    fun `a switch to a note stores the note draft of the server`() = runTest {
        val store = store()
        store.write(
            PersistedFlow(
                pendingScreenshot = staged,
                analysis = existingAnalysis,
                pendingKindSwitch = AnalysisKind.Note,
            ),
        )
        api.switchKindResponse = AnalyzeResponseDto(
            outcome = "draft",
            kind = "note",
            analysisId = "an_old",
            expiresAt = "2026-09-10T00:00:00.000Z",
            draft = Json.parseToJsonElement(
                """{ "title": "Team dinner", "text": "Friday 7 pm at Pho Garden", "links": [] }""",
            ) as kotlinx.serialization.json.JsonObject,
            alternativeKinds = listOf("calendar"),
        )
        val repository = repository(store)

        val switched = (repository.switchKind() as AppResult.Success).data as DraftAnalysis.Note

        assertEquals(listOf("note"), api.switchedKinds.map { it.kind })
        assertEquals(NoteDraft(title = "Team dinner", text = "Friday 7 pm at Pho Garden"), switched.draft)
        assertEquals(switched, store.read().analysis)
        assertNull(store.read().pendingKindSwitch)
    }

    // --- contact --------------------------------------------------------------------------------
    // Invented values. The phone numbers are not real, and the domain is example.com.

    private val anna = ContactCard(
        name = "Anna Tran",
        company = "Northwind Studio",
        phones = listOf("+84 90 555 0101"),
        emails = listOf("anna@example.com"),
    )
    private val minh = ContactCard(name = "Minh Le", phones = listOf("090 555 0102"))

    private val contactAnalysis = DraftAnalysis.Contact(
        analysisId = "an_contact",
        expiresAt = "2026-09-10T00:00:00.000Z",
        draft = ContactDraft(candidates = listOf(anna, minh)),
    )

    @Test
    fun `updateContactDraft stores the edits and the chosen candidate`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged, analysis = contactAnalysis))
        val repository = repository(store)

        val edited = contactAnalysis.draft.select(1).withCard(minh.copy(phones = listOf("090 555 0109")))
        assertEquals(AppResult.Success(Unit), repository.updateContactDraft(edited))

        assertEquals(contactAnalysis.copy(draft = edited), store.read().analysis)
        assertTrue(store.read().draftEdited)
    }

    @Test
    fun `choosing another contact does not mark the draft as edited`() = runTest {
        val store = store()
        store.write(PersistedFlow(analysis = contactAnalysis))
        val repository = repository(store)

        repository.updateContactDraft(contactAnalysis.draft.select(1))

        assertFalse(store.read().draftEdited)
        assertEquals(minh, (store.read().analysis as DraftAnalysis.Contact).draft.card)
    }

    /**
     * The rows go to the server as the screen has them, with an emptied row. The server drops the
     * empty row, and it names a wrong row by its place in this list.
     */
    @Test
    fun `confirmContact sends the rows of the screen, empties the flow and deletes the cached file`() = runTest {
        val store = store()
        store.write(PersistedFlow(pendingScreenshot = staged, analysis = contactAnalysis))
        val repository = repository(store)

        val reviewed = anna.copy(jobTitle = "Designer", phones = listOf("", "+84 90 555 0101"))
        assertEquals(AppResult.Success("contact-1"), repository.confirmContact(reviewed))

        assertEquals(
            listOf(
                ContactBodyDto(
                    name = "Anna Tran",
                    company = "Northwind Studio",
                    jobTitle = "Designer",
                    phones = listOf("", "+84 90 555 0101"),
                    emails = listOf("anna@example.com"),
                ),
            ),
            api.finalizedContacts,
        )
        assertEquals(emptyFlow, store.read())
        assertEquals(listOf(staged.uri), cache.deleted)
    }

    /** The server refused a row. Its message names the row, and the user can fix it and save. */
    @Test
    fun `a failed confirmContact keeps the flow and returns the field errors of the server`() = runTest {
        val store = store()
        val before = PersistedFlow(pendingScreenshot = staged, analysis = contactAnalysis)
        store.write(before)
        api.finalizeContactFailure = FakeRemnaApi.httpError(
            422,
            """{"code":"INVALID_CONTACT_DRAFT","message":"Review the highlighted contact fields.",
               "fieldErrors":{"phones.0":"This is not a phone number."}}""",
        )
        val repository = repository(store)

        val result = repository.confirmContact(anna.copy(phones = listOf("call me")))

        val error = (result as AppResult.Failure).error as DomainError.Api
        assertEquals("INVALID_CONTACT_DRAFT", error.code)
        assertEquals(before, store.read())
        assertTrue(cache.deleted.isEmpty())
    }

    // --- kind switch ----------------------------------------------------------------------------

    /** The server's answer to a switch from the calendar draft to the vocabulary one. */
    private val switchedToVocabularyResponse = AnalyzeResponseDto(
        outcome = "draft",
        kind = "vocabulary",
        analysisId = "an_old",
        expiresAt = "2026-09-10T00:00:00.000Z",
        draft = Json.parseToJsonElement(
            """
            {
              "sourceSentence": "$VOCABULARY_SENTENCE",
              "candidates": [
                { "term": "skepticism", "surfaceForm": "skepticism", "definition": "An attitude of doubt." }
              ],
              "selectedTerm": null
            }
            """.trimIndent(),
        ) as kotlinx.serialization.json.JsonObject,
        alternativeKinds = listOf("calendar"),
    )

    @Test
    fun `requestKindSwitch writes the kind and sends nothing`() = runTest {
        val store = store()
        val before = PersistedFlow(pendingScreenshot = staged, analysis = existingAnalysis)
        store.write(before)
        val repository = repository(store)

        assertEquals(AppResult.Success(Unit), repository.requestKindSwitch(AnalysisKind.Vocabulary))

        assertEquals(before.copy(pendingKindSwitch = AnalysisKind.Vocabulary), store.read())
        assertTrue(api.switchedKinds.isEmpty())
    }

    /** The event's id lives only in this flow, and a switch would change the draft under it. */
    @Test
    fun `requestKindSwitch fails when an Android event already exists`() = runTest {
        val store = store()
        store.write(resumedFlow)
        val repository = repository(store)

        assertTrue(repository.requestKindSwitch(AnalysisKind.Vocabulary) is AppResult.Failure)

        assertEquals(resumedFlow, store.read())
    }

    @Test
    fun `requestKindSwitch for the kind the draft is on writes nothing`() = runTest {
        val store = store()
        val before = PersistedFlow(pendingScreenshot = staged, analysis = existingAnalysis)
        store.write(before)
        val repository = repository(store)

        assertEquals(AppResult.Success(Unit), repository.requestKindSwitch(AnalysisKind.Calendar))

        assertEquals(before, store.read())
    }

    @Test
    fun `switchKind stores the new draft and clears what belonged to the old one`() = runTest {
        val store = store()
        store.write(
            PersistedFlow(
                pendingScreenshot = staged,
                analysis = existingAnalysis,
                pendingKindSwitch = AnalysisKind.Vocabulary,
                draftEdited = true,
            ),
        )
        api.switchKindResponse = switchedToVocabularyResponse
        val repository = repository(store)

        val result = repository.switchKind()

        val stored = store.read()
        assertEquals(AppResult.Success(stored.analysis), result)
        val analysis = stored.analysis as DraftAnalysis.Vocabulary
        assertEquals("an_old", analysis.analysisId)
        assertEquals(listOf("skepticism"), analysis.draft.candidates.map { it.card.term })
        assertEquals(listOf(AnalysisKind.Calendar), analysis.alternativeKinds)
        assertNull(stored.pendingKindSwitch)
        assertFalse(stored.draftEdited)
        // The screenshot stays: the draft still needs it, and so does a switch back.
        assertEquals(staged, stored.pendingScreenshot)
        assertTrue(cache.deleted.isEmpty())
    }

    @Test
    fun `switchKind sends the asked kind and the device context`() = runTest {
        val store = store()
        store.write(PersistedFlow(analysis = existingAnalysis, pendingKindSwitch = AnalysisKind.Vocabulary))
        api.switchKindResponse = switchedToVocabularyResponse
        val repository = repository(store)

        repository.switchKind()

        val sent = api.switchedKinds.single()
        assertEquals("vocabulary", sent.kind)
        assertEquals("Asia/Ho_Chi_Minh", sent.context.timeZone)
    }

    /** The model can run for a switch, and only the analyze client waits long enough for it. */
    @Test
    fun `switchKind goes through the analyze client`() = runTest {
        val store = store()
        store.write(PersistedFlow(analysis = existingAnalysis, pendingKindSwitch = AnalysisKind.Vocabulary))
        val longTimeoutApi = FakeRemnaApi().apply { switchKindResponse = switchedToVocabularyResponse }
        val repository = repository(store, analyzeApi = longTimeoutApi)

        assertTrue(repository.switchKind() is AppResult.Success)

        assertEquals(1, longTimeoutApi.switchedKinds.size)
        assertTrue(api.switchedKinds.isEmpty())
    }

    @Test
    fun `switchKind drops the word selection when the draft becomes an event`() = runTest {
        val store = store()
        store.write(
            PersistedFlow(
                analysis = vocabularyAnalysis,
                vocabularySelection = VocabularySelection("skepticism", skepticism.card),
                pendingKindSwitch = AnalysisKind.Calendar,
            ),
        )
        api.switchKindResponse = calendarDraftResponse.copy(analysisId = "an_voc")
        val repository = repository(store)

        repository.switchKind()

        val stored = store.read()
        assertTrue(stored.analysis is DraftAnalysis.Calendar)
        assertNull(stored.vocabularySelection)
    }

    /** The server did not switch, so the draft the user had is still the right one. */
    @Test
    fun `KIND_NOT_FOUND clears the pending kind and keeps the old draft`() = runTest {
        val store = store()
        val before = PersistedFlow(pendingScreenshot = staged, analysis = existingAnalysis, draftEdited = true)
        store.write(before.copy(pendingKindSwitch = AnalysisKind.Vocabulary))
        api.switchKindFailure = FakeRemnaApi.httpError(
            422,
            """{"code":"KIND_NOT_FOUND","message":"Remnas found nothing of that kind in this screenshot."}""",
        )
        val repository = repository(store)

        val result = repository.switchKind()

        assertTrue((result as AppResult.Failure).error.isKindNotFound)
        assertEquals(before, store.read())
    }

    /**
     * The server did not switch, and it gives the same answer until the week ends. A pending kind
     * that stays would make Resume open the switch screen and send the blocked request again.
     */
    @Test
    fun `a blocked switch clears the pending kind and keeps the old draft`() = runTest {
        val store = store()
        val before = PersistedFlow(pendingScreenshot = staged, analysis = existingAnalysis, draftEdited = true)
        store.write(before.copy(pendingKindSwitch = AnalysisKind.Vocabulary))
        api.switchKindFailure = FakeRemnaApi.httpError(
            429,
            """{"code":"SCAN_LIMIT_REACHED","message":"You used all scans of this week."}""",
        )
        val repository = repository(store)

        val result = repository.switchKind()

        assertTrue((result as AppResult.Failure).error.isScanLimitReached)
        assertEquals(before, store.read())
        assertNull(store.read().pendingKindSwitch)
        assertTrue(cache.deleted.isEmpty())
        assertEquals(1, usage.refreshCalls)
    }

    @Test
    fun `the usage is loaded again after a switch`() = runTest {
        val store = store()
        store.write(PersistedFlow(analysis = existingAnalysis, pendingKindSwitch = AnalysisKind.Vocabulary))
        api.switchKindResponse = switchedToVocabularyResponse
        val repository = repository(store)

        repository.switchKind()

        assertEquals(1, usage.refreshCalls)
    }

    /**
     * Nothing is known about the server here: the request may never have left the phone, or the
     * answer may have been lost on the way back. Keeping the kind is what lets the next call find out.
     */
    @Test
    fun `a failure with no clear answer keeps the pending kind`() = runTest {
        val store = store()
        val before = PersistedFlow(
            pendingScreenshot = staged,
            analysis = existingAnalysis,
            pendingKindSwitch = AnalysisKind.Vocabulary,
        )
        store.write(before)
        val repository = repository(store)

        api.switchKindFailure = java.io.IOException("connection reset")
        assertTrue(repository.switchKind() is AppResult.Failure)
        assertEquals(before, store.read())

        api.switchKindFailure = FakeRemnaApi.httpError(
            504,
            """{"code":"ANALYSIS_TIMEOUT","message":"Screenshot analysis timed out. Try again."}""",
        )
        assertTrue(repository.switchKind() is AppResult.Failure)
        assertEquals(before, store.read())

        // The same request again, and this time the answer arrives.
        api.switchKindFailure = null
        api.switchKindResponse = switchedToVocabularyResponse
        assertTrue(repository.switchKind() is AppResult.Success)
        assertEquals(3, api.switchedKinds.size)
        assertNull(store.read().pendingKindSwitch)
    }

    /**
     * The server answers this while an earlier request of the same switch still runs the model, for
     * example the one whose answer this phone stopped waiting for. That request finishes on its own,
     * so the same request a moment later gets the draft with no second model call.
     */
    @Test
    fun `KIND_SWITCH_IN_PROGRESS keeps the pending kind, and the next call gets the draft`() = runTest {
        val store = store()
        val before = PersistedFlow(
            pendingScreenshot = staged,
            analysis = existingAnalysis,
            pendingKindSwitch = AnalysisKind.Vocabulary,
        )
        store.write(before)
        val repository = repository(store)
        val message = "Remnas is still reading this screenshot. Try again in a moment."
        api.switchKindFailure =
            FakeRemnaApi.httpError(409, """{"code":"KIND_SWITCH_IN_PROGRESS","message":"$message"}""")

        val result = repository.switchKind()

        // The screen shows the server's own text, next to Retry.
        assertEquals(message, ((result as AppResult.Failure).error as DomainError.Api).message)
        assertEquals(before, store.read())

        api.switchKindFailure = null
        api.switchKindResponse = switchedToVocabularyResponse
        assertTrue(repository.switchKind() is AppResult.Success)
        assertNull(store.read().pendingKindSwitch)
    }

    @Test
    fun `ANALYSIS_NOT_FOUND on a switch clears the flow and deletes the cached screenshot`() = runTest {
        val store = store()
        store.write(
            PersistedFlow(
                pendingScreenshot = staged,
                analysis = existingAnalysis,
                pendingKindSwitch = AnalysisKind.Vocabulary,
            ),
        )
        api.switchKindFailure = FakeRemnaApi.httpError(
            404,
            """{"code":"ANALYSIS_NOT_FOUND","message":"Draft was not found or has expired."}""",
        )
        val repository = repository(store)

        val result = repository.switchKind()

        assertTrue((result as AppResult.Failure).error.isAnalysisGone)
        assertEquals(emptyFlow, store.read())
        assertEquals(listOf(staged.uri), cache.deleted)
    }

    @Test
    fun `switchKind with nothing pending fails without a request`() = runTest {
        val store = store()
        store.write(PersistedFlow(analysis = existingAnalysis))
        val repository = repository(store)

        assertTrue(repository.switchKind() is AppResult.Failure)

        assertTrue(api.switchedKinds.isEmpty())
    }

    /** The dialog in front of a switch is only worth showing when there is something to lose. */
    @Test
    fun `an edit marks the calendar draft as edited, and the same value again does not`() = runTest {
        val store = store()
        store.write(PersistedFlow(analysis = existingAnalysis))
        val repository = repository(store)

        repository.updateCalendarDraft(existingAnalysis.draft)
        assertFalse(store.read().draftEdited)

        repository.updateCalendarDraft(existingAnalysis.draft.copy(title = "New title"))
        assertTrue(store.read().draftEdited)

        // Typing the old title back does not un-edit it: the flag says "the user touched this".
        repository.updateCalendarDraft(existingAnalysis.draft)
        assertTrue(store.read().draftEdited)
    }

    @Test
    fun `an edit marks the word card as edited, and choosing a word does not`() = runTest {
        val store = store()
        store.write(PersistedFlow(analysis = vocabularyAnalysis))
        val repository = repository(store)

        repository.selectCandidate(skepticism)
        repository.updateVocabularyCard(skepticism.card)
        assertFalse(store.read().draftEdited)

        repository.updateVocabularyCard(skepticism.card.copy(definition = "A doubting attitude."))
        assertTrue(store.read().draftEdited)
    }

    @Test
    fun `a new analysis starts with no edits and no pending switch`() = runTest {
        val store = store()
        store.write(
            PersistedFlow(pendingScreenshot = staged, pendingKindSwitch = AnalysisKind.Vocabulary, draftEdited = true),
        )
        api.analyzeResponse = calendarDraftResponse
        val repository = repository(store)

        repository.analyze()

        val stored = store.read()
        assertNull(stored.pendingKindSwitch)
        assertFalse(stored.draftEdited)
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

    private fun TestScope.repository(
        store: AnalysisFlowDataStore,
        analyzeApi: FakeRemnaApi = api,
    ): DefaultAnalysisFlowRepository {
        val upload = File(temporaryFolder.root, "upload.png").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        cache = FakeScreenshotCache(backingFile = upload)
        return DefaultAnalysisFlowRepository(
            analyzeApi = analyzeApi,
            api = api,
            analytics = analytics,
            dataStore = store,
            screenshots = cache,
            contextFactory = AnalysisContextFactory(FIXED_CLOCK, languages),
            connectivity = connectivity,
            calendars = calendars,
            usage = usage,
            clock = FIXED_CLOCK,
            // Built exactly as NetworkModule builds it. explicitNulls stays on: the reservation body
            // has to send its null keys, or the server answers 422.
            json = Json {
                ignoreUnknownKeys = true
                explicitNulls = true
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

        const val VOCABULARY_SENTENCE = "The proposal was met with considerable skepticism."
    }
}
