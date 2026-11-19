package com.dong.remna.core.testing

import com.dong.remna.core.data.analysis.AnalyzeResponseDto
import com.dong.remna.core.data.analysis.CalendarReserveResponseDto
import com.dong.remna.core.data.analysis.ContactBodyDto
import com.dong.remna.core.data.analysis.FinalizeCalendarDto
import com.dong.remna.core.data.analysis.FinalizeEnvelopeDto
import com.dong.remna.core.data.analysis.NoteBodyDto
import com.dong.remna.core.data.analysis.PlaceBodyDto
import com.dong.remna.core.data.analysis.ReminderBodyDto
import com.dong.remna.core.data.analysis.ReservationDraftDto
import com.dong.remna.core.data.analysis.SavedItemRefDto
import com.dong.remna.core.data.analysis.SelectTermDto
import com.dong.remna.core.data.analysis.SelectionResponseDto
import com.dong.remna.core.data.analysis.SwitchKindDto
import com.dong.remna.core.data.analysis.TaskBodyDto
import com.dong.remna.core.data.analysis.VocabularyCardDto
import com.dong.remna.core.data.analysis.VocabularyDraftDto
import com.dong.remna.core.data.billing.GooglePurchaseDto
import com.dong.remna.core.data.billing.PurchasePlanDto
import com.dong.remna.core.data.feedback.FeedbackDto
import com.dong.remna.core.data.library.AnkiNoteLinkDto
import com.dong.remna.core.data.library.CalendarEventLinkDto
import com.dong.remna.core.data.library.SavedItemEnvelopeDto
import com.dong.remna.core.data.network.RemnaApi
import com.dong.remna.core.data.usage.ScanUsageDto
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response

/**
 * The backend, scripted.
 *
 * Failures are raised as real [HttpException]s over a real error body, because that is the only way
 * to exercise the path the app actually takes: `apiCall` reads the body itself and turns
 * `{code, message}` into a `DomainError.Api`. A fake that returned a ready-made `DomainError` would
 * test nothing but the fake.
 */
class FakeRemnaApi(private val journal: TestJournal? = null) : RemnaApi {

    var analyzeResponse: AnalyzeResponseDto? = null
    var analyzeFailure: Throwable? = null
    var cancelFailure: Throwable? = null

    var analyzeCalls = 0
    val cancelledAnalysisIds = mutableListOf<String>()
    var lastIdempotencyKey: String? = null
    var lastContext: String? = null

    /** Defaults to a plain reservation, since that is what almost every confirm test starts from. */
    var reserveResponse: CalendarReserveResponseDto = CalendarReserveResponseDto(
        analysisId = "analysis-1",
        status = "reserved",
        startAt = RESERVED_START_AT,
        endAt = RESERVED_END_AT,
    )
    var reserveFailure: Throwable? = null

    var finalizeResponse: FinalizeEnvelopeDto = FinalizeEnvelopeDto(
        outcome = "existing_item",
        item = SavedItemRefDto(id = "item-1"),
    )
    var finalizeFailure: Throwable? = null

    /** The drafts each reserve was asked for, so a test can assert the edits reached the wire. */
    val reservedDrafts = mutableListOf<ReservationDraftDto>()
    val finalizedBodies = mutableListOf<FinalizeCalendarDto>()

    override suspend fun analyze(
        idempotencyKey: String,
        screenshot: MultipartBody.Part,
        context: RequestBody,
    ): AnalyzeResponseDto {
        analyzeCalls++
        lastIdempotencyKey = idempotencyKey
        lastContext = context.readText()
        analyzeFailure?.let { throw it }
        return requireNotNull(analyzeResponse) { "No analyze response was scripted." }
    }

    override suspend fun cancelAnalysis(analysisId: String) {
        journal?.record("cancelAnalysis")
        cancelledAnalysisIds += analysisId
        cancelFailure?.let { throw it }
    }

    override suspend fun reserveCalendar(analysisId: String, draft: ReservationDraftDto): CalendarReserveResponseDto {
        journal?.record("reserveCalendar")
        reservedDrafts += draft
        reserveFailure?.let { throw it }
        return reserveResponse
    }

    override suspend fun finalizeCalendar(analysisId: String, body: FinalizeCalendarDto): FinalizeEnvelopeDto {
        journal?.record("finalizeCalendar")
        finalizedBodies += body
        finalizeFailure?.let { throw it }
        return finalizeResponse
    }

    // The kind switch.

    var switchKindResponse: AnalyzeResponseDto? = null
    var switchKindFailure: Throwable? = null

    /** Every switch that reached the wire, so a test can assert the kind and that one was sent at all. */
    val switchedKinds = mutableListOf<SwitchKindDto>()

    override suspend fun switchKind(analysisId: String, body: SwitchKindDto): AnalyzeResponseDto {
        journal?.record("switchKind")
        switchedKinds += body
        switchKindFailure?.let { throw it }
        return requireNotNull(switchKindResponse) { "No switch response was scripted." }
    }

    // Vocabulary.

    /** What the selection call answers. Defaults to a draft that selected nothing. */
    var selectTermResponse: SelectionResponseDto = SelectionResponseDto(draft = VocabularyDraftDto())
    var selectTermFailure: Throwable? = null

    var finalizeVocabularyResponse: FinalizeEnvelopeDto = FinalizeEnvelopeDto(
        outcome = "existing_item",
        item = SavedItemRefDto(id = "word-1"),
    )
    var finalizeVocabularyFailure: Throwable? = null

    val selectedTerms = mutableListOf<String>()

    /** The `language` of every word selection. */
    val selectedTermLanguages = mutableListOf<String>()
    val finalizedCards = mutableListOf<VocabularyCardDto>()

    override suspend fun selectTerm(analysisId: String, body: SelectTermDto): SelectionResponseDto {
        journal?.record("selectTerm")
        selectedTerms += body.term
        selectedTermLanguages += body.language
        selectTermFailure?.let { throw it }
        return selectTermResponse
    }

    override suspend fun finalizeVocabulary(analysisId: String, body: VocabularyCardDto): FinalizeEnvelopeDto {
        journal?.record("finalizeVocabulary")
        finalizedCards += body
        finalizeVocabularyFailure?.let { throw it }
        return finalizeVocabularyResponse
    }

    // Place.

    var finalizePlaceResponse: FinalizeEnvelopeDto = FinalizeEnvelopeDto(
        outcome = "existing_item",
        item = SavedItemRefDto(id = "place-1"),
    )
    var finalizePlaceFailure: Throwable? = null
    val finalizedPlaces = mutableListOf<PlaceBodyDto>()

    override suspend fun finalizePlace(analysisId: String, body: PlaceBodyDto): FinalizeEnvelopeDto {
        journal?.record("finalizePlace")
        finalizedPlaces += body
        finalizePlaceFailure?.let { throw it }
        return finalizePlaceResponse
    }

    // Contact.

    var finalizeContactResponse: FinalizeEnvelopeDto = FinalizeEnvelopeDto(
        outcome = "existing_item",
        item = SavedItemRefDto(id = "contact-1"),
    )
    var finalizeContactFailure: Throwable? = null
    val finalizedContacts = mutableListOf<ContactBodyDto>()

    override suspend fun finalizeContact(analysisId: String, body: ContactBodyDto): FinalizeEnvelopeDto {
        journal?.record("finalizeContact")
        finalizedContacts += body
        finalizeContactFailure?.let { throw it }
        return finalizeContactResponse
    }

    // Task and reminder.

    var finalizeTaskResponse: FinalizeEnvelopeDto = FinalizeEnvelopeDto(
        outcome = "existing_item",
        item = SavedItemRefDto(id = "task-1"),
    )
    var finalizeTaskFailure: Throwable? = null
    val finalizedTasks = mutableListOf<TaskBodyDto>()

    override suspend fun finalizeTask(analysisId: String, body: TaskBodyDto): FinalizeEnvelopeDto {
        journal?.record("finalizeTask")
        finalizedTasks += body
        finalizeTaskFailure?.let { throw it }
        return finalizeTaskResponse
    }

    var finalizeReminderResponse: FinalizeEnvelopeDto = FinalizeEnvelopeDto(
        outcome = "existing_item",
        item = SavedItemRefDto(id = "reminder-1"),
    )
    var finalizeReminderFailure: Throwable? = null
    val finalizedReminders = mutableListOf<ReminderBodyDto>()

    override suspend fun finalizeReminder(analysisId: String, body: ReminderBodyDto): FinalizeEnvelopeDto {
        journal?.record("finalizeReminder")
        finalizedReminders += body
        finalizeReminderFailure?.let { throw it }
        return finalizeReminderResponse
    }

    var finalizeNoteResponse: FinalizeEnvelopeDto = FinalizeEnvelopeDto(
        outcome = "existing_item",
        item = SavedItemRefDto(id = "note-1"),
    )
    var finalizeNoteFailure: Throwable? = null
    val finalizedNotes = mutableListOf<NoteBodyDto>()

    override suspend fun finalizeNote(analysisId: String, body: NoteBodyDto): FinalizeEnvelopeDto {
        journal?.record("finalizeNote")
        finalizedNotes += body
        finalizeNoteFailure?.let { throw it }
        return finalizeNoteResponse
    }

    // The library. The list defaults to empty, which is a fresh install.

    var itemList: List<SavedItemEnvelopeDto> = emptyList()
    var listFailure: Throwable? = null

    /** When set, [items] waits for it. For a list request that is still on the way. */
    var listGate: kotlinx.coroutines.CompletableDeferred<Unit>? = null

    /** What a single-item read answers. A missing entry is a 404, as the backend gives. */
    var itemsById: Map<String, SavedItemEnvelopeDto> = emptyMap()

    var deleteItemFailure: Throwable? = null

    val deletedItemIds = mutableListOf<String>()
    var listCalls = 0
    val readItemIds = mutableListOf<String>()

    override suspend fun items(): List<SavedItemEnvelopeDto> {
        listCalls++
        val answer = itemList
        listGate?.await()
        listFailure?.let { throw it }
        return answer
    }

    override suspend fun item(id: String): SavedItemEnvelopeDto {
        readItemIds += id
        return itemsById[id] ?: throw notFound("ITEM_NOT_FOUND")
    }

    override suspend fun deleteItem(id: String) {
        journal?.record("deleteItem")
        deletedItemIds += id
        deleteItemFailure?.let { throw it }
    }

    var linkAnkiNoteFailure: Throwable? = null

    /** Item id to note id, one entry per call. */
    val linkedAnkiNotes = mutableListOf<Pair<String, String>>()

    override suspend fun linkAnkiNote(id: String, body: AnkiNoteLinkDto) {
        journal?.record("linkAnkiNote")
        linkedAnkiNotes += id to body.noteId
        linkAnkiNoteFailure?.let { throw it }
    }

    var linkCalendarEventFailure: Throwable? = null

    /** Item id to event id, one entry per call. */
    val linkedCalendarEvents = mutableListOf<Pair<String, String>>()

    override suspend fun linkCalendarEvent(id: String, body: CalendarEventLinkDto) {
        journal?.record("linkCalendarEvent")
        linkedCalendarEvents += id to body.eventId
        linkCalendarEventFailure?.let { throw it }
    }

    // Scan usage and feedback.

    var usageResponse: ScanUsageDto = ScanUsageDto(
        plan = "free",
        used = 1,
        limit = 3,
        resetsAt = "2026-10-19T00:00:00.000Z",
    )
    var usageFailure: Throwable? = null

    /** When set, [usage] waits for it. For a usage request that is still on the way. */
    var usageGate: kotlinx.coroutines.CompletableDeferred<Unit>? = null
    var usageCalls = 0

    override suspend fun usage(): ScanUsageDto {
        journal?.record("usage")
        usageCalls++
        val answer = usageResponse
        usageGate?.await()
        usageFailure?.let { throw it }
        return answer
    }

    var feedbackFailure: Throwable? = null
    val sentFeedback = mutableListOf<FeedbackDto>()

    override suspend fun sendFeedback(body: FeedbackDto) {
        sentFeedback += body
        feedbackFailure?.let { throw it }
    }

    // Google Play purchases.

    /** The answer for a token with no entry in [purchaseFailures]. */
    var purchasePlan = "pro"

    /** A failure per purchase token. */
    val purchaseFailures = mutableMapOf<String, Throwable>()
    val registeredPurchases = mutableListOf<String>()

    override suspend fun registerGooglePurchase(body: GooglePurchaseDto): PurchasePlanDto {
        journal?.record("registerGooglePurchase")
        registeredPurchases += body.purchaseToken
        purchaseFailures[body.purchaseToken]?.let { throw it }
        return PurchasePlanDto(purchasePlan)
    }

    private fun notFound(code: String): HttpException =
        httpError(404, """{"code":"$code","message":"Item was not found."}""")

    private fun RequestBody.readText(): String = okio.Buffer().also { writeTo(it) }.readUtf8()

    companion object {
        fun httpError(status: Int, body: String): HttpException =
            HttpException(Response.error<Unit>(status, body.toResponseBody(JSON)))

        /** 2026-09-02 09:30 to 10:30 in Asia/Ho_Chi_Minh, which is UTC+7 all year. */
        const val RESERVED_START_AT = "2026-09-02T02:30:00.000Z"
        const val RESERVED_END_AT = "2026-09-02T03:30:00.000Z"

        private val JSON = "application/json".toMediaType()
    }
}
