package com.dong.remna.core.testing

import com.dong.remna.core.data.analysis.AnalyzeResponseDto
import com.dong.remna.core.data.analysis.CalendarReserveResponseDto
import com.dong.remna.core.data.analysis.FinalizeCalendarDto
import com.dong.remna.core.data.analysis.FinalizeEnvelopeDto
import com.dong.remna.core.data.analysis.ReservationDraftDto
import com.dong.remna.core.data.analysis.SavedItemRefDto
import com.dong.remna.core.data.analysis.SelectTermDto
import com.dong.remna.core.data.analysis.SelectionResponseDto
import com.dong.remna.core.data.analysis.VocabularyCardDto
import com.dong.remna.core.data.analysis.VocabularyDraftDto
import com.dong.remna.core.data.library.CalendarItemDetailDto
import com.dong.remna.core.data.library.CalendarItemDto
import com.dong.remna.core.data.library.VocabularyItemDetailDto
import com.dong.remna.core.data.library.VocabularyItemDto
import com.dong.remna.core.data.network.RemnaApi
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
    val finalizedCards = mutableListOf<VocabularyCardDto>()

    override suspend fun selectTerm(analysisId: String, body: SelectTermDto): SelectionResponseDto {
        journal?.record("selectTerm")
        selectedTerms += body.term
        selectTermFailure?.let { throw it }
        return selectTermResponse
    }

    override suspend fun finalizeVocabulary(analysisId: String, body: VocabularyCardDto): FinalizeEnvelopeDto {
        journal?.record("finalizeVocabulary")
        finalizedCards += body
        finalizeVocabularyFailure?.let { throw it }
        return finalizeVocabularyResponse
    }

    // The library. Lists default to empty, which is a fresh install.

    var calendarItemList: List<CalendarItemDto> = emptyList()
    var vocabularyItemList: List<VocabularyItemDto> = emptyList()
    var listCalendarFailure: Throwable? = null
    var listVocabularyFailure: Throwable? = null

    /** What a single-item read answers. A missing entry is a 404, as the backend gives. */
    var calendarItemsById: Map<String, CalendarItemDto> = emptyMap()
    var vocabularyItemsById: Map<String, VocabularyItemDto> = emptyMap()

    var deleteCalendarItemFailure: Throwable? = null
    var deleteVocabularyItemFailure: Throwable? = null

    val deletedCalendarItemIds = mutableListOf<String>()
    val deletedVocabularyItemIds = mutableListOf<String>()
    var calendarListCalls = 0
    var vocabularyListCalls = 0
    val readItemIds = mutableListOf<String>()

    override suspend fun calendarItems(): List<CalendarItemDetailDto> {
        calendarListCalls++
        listCalendarFailure?.let { throw it }
        return calendarItemList.map { CalendarItemDetailDto(it) }
    }

    override suspend fun vocabularyItems(): List<VocabularyItemDetailDto> {
        vocabularyListCalls++
        listVocabularyFailure?.let { throw it }
        return vocabularyItemList.map { VocabularyItemDetailDto(it) }
    }

    override suspend fun calendarItem(id: String): CalendarItemDetailDto {
        readItemIds += id
        val item = calendarItemsById[id] ?: throw notFound("CALENDAR_ITEM_NOT_FOUND")
        return CalendarItemDetailDto(item)
    }

    override suspend fun vocabularyItem(id: String): VocabularyItemDetailDto {
        readItemIds += id
        val item = vocabularyItemsById[id] ?: throw notFound("VOCABULARY_ITEM_NOT_FOUND")
        return VocabularyItemDetailDto(item)
    }

    override suspend fun deleteCalendarItem(id: String) {
        journal?.record("deleteCalendarItem")
        deletedCalendarItemIds += id
        deleteCalendarItemFailure?.let { throw it }
    }

    override suspend fun deleteVocabularyItem(id: String) {
        journal?.record("deleteVocabularyItem")
        deletedVocabularyItemIds += id
        deleteVocabularyItemFailure?.let { throw it }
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
