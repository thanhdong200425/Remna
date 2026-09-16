package com.dong.remna.core.data.network

import com.dong.remna.core.data.analysis.AnalyzeResponseDto
import com.dong.remna.core.data.analysis.CalendarItemEnvelopeDto
import com.dong.remna.core.data.analysis.CalendarReserveResponseDto
import com.dong.remna.core.data.analysis.FinalizeCalendarDto
import com.dong.remna.core.data.analysis.ReservationDraftDto
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path

/**
 * Every call Remna makes, in one interface — PLAN.md's "One `RemnaApi` Retrofit interface, one
 * file".
 *
 * Calls land with the milestone that needs them: analyze and cancel with M1, reservation and
 * finalize with M2, the item lists with M3, selection with M4. The mapping table in PLAN.md →
 * "API mapping" is the specification for all of them.
 */
interface RemnaApi {

    /**
     * `POST /analyses` — the one call that matters.
     *
     * Two things about it are settled and should not be re-litigated:
     *
     * - It can block for about 125 seconds (`MAX_ATTEMPTS=2 × ATTEMPT_TIMEOUT_MS=60_000`), so it is
     *   issued through the [AnalyzeClient]-qualified Retrofit, never the shared one. See
     *   [NetworkModule].
     * - It sits behind a repository seam, because the Cloudflare Workers rewrite may turn it into
     *   submit-and-poll or a split upload (`android/CLAUDE.md` → Backend). Nothing above `data`
     *   should be shaped around it being a single blocking call.
     *
     * [context] is a [RequestBody] and not a `String` on purpose. Retrofit runs a non-`RequestBody`
     * part through the configured converter, and the kotlinx-serialization one would encode a
     * String as a *JSON string* — `"{\"now\":…}"`, quotes and escapes included — which the
     * backend's `JSON.parse` would hand back as text rather than an object. Building the part by
     * hand is what keeps the field the raw JSON the server expects.
     *
     * [idempotencyKey] must be a UUID; the backend rejects anything else with
     * `INVALID_IDEMPOTENCY_KEY`. Reusing one with the same bytes returns the existing analysis
     * instead of paying for a second model call.
     */
    @Multipart
    @POST("analyses")
    suspend fun analyze(
        @Header("Idempotency-Key") idempotencyKey: String,
        @Part screenshot: MultipartBody.Part,
        @Part("context") context: RequestBody,
    ): AnalyzeResponseDto

    /**
     * `DELETE /analyses/{id}` — reject or discard a draft. Answers 204 with no body.
     *
     * A 404 means the draft is already gone, which is the state the caller wanted, so the
     * repository treats it as success (PLAN.md → "API mapping").
     */
    @DELETE("analyses/{id}")
    suspend fun cancelAnalysis(@Path("id") analysisId: String)

    /**
     * `POST /analyses/{id}/reservation` — hand the edited draft over and get back real instants.
     *
     * The answer's `startAt` / `endAt` are the resolved moments, computed by the server in the
     * draft's own timezone. **They are what the Android event is built from.** Resolving the
     * wall-clock strings again on the device would drift for any event outside the phone's zone,
     * and would disagree with the item the backend has already stored.
     *
     * Two things about the reply are easy to miss. It is not always a reservation: when the analysis
     * has already been confirmed, `AnalysisService.reserve` returns the saved-item envelope instead.
     * And a draft the server will not accept comes back 422 `INVALID_CALENDAR_DRAFT` with a
     * `fieldErrors` map keyed by the same names [com.dong.remna.core.domain.calendar.CalendarField]
     * serializes to, so it maps straight onto the form.
     */
    @POST("analyses/{id}/reservation")
    suspend fun reserveCalendar(
        @Path("id") analysisId: String,
        @Body draft: ReservationDraftDto,
    ): CalendarReserveResponseDto

    /**
     * `POST /analyses/{id}/finalize` — the event exists on the device, record it server-side.
     *
     * The body carries no event data at all, only the two Android ids: the server re-validates the
     * `reservedDraft` it stored during [reserveCalendar] and treats that as the truth. It is also
     * **idempotent** — a second call for an analysis that already has an item returns that same
     * item rather than creating another. That is what makes the crash-resume path safe, and it is
     * why a retry after a lost response cannot double-book anything.
     */
    @POST("analyses/{id}/finalize")
    suspend fun finalizeCalendar(
        @Path("id") analysisId: String,
        @Body body: FinalizeCalendarDto,
    ): CalendarItemEnvelopeDto
}
