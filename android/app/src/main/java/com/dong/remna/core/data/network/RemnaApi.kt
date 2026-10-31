package com.dong.remna.core.data.network

import com.dong.remna.core.data.analysis.AnalyzeResponseDto
import com.dong.remna.core.data.analysis.CalendarReserveResponseDto
import com.dong.remna.core.data.analysis.ContactBodyDto
import com.dong.remna.core.data.analysis.FinalizeCalendarDto
import com.dong.remna.core.data.analysis.FinalizeEnvelopeDto
import com.dong.remna.core.data.analysis.NoteBodyDto
import com.dong.remna.core.data.analysis.PlaceBodyDto
import com.dong.remna.core.data.analysis.ReminderBodyDto
import com.dong.remna.core.data.analysis.ReservationDraftDto
import com.dong.remna.core.data.analysis.SelectTermDto
import com.dong.remna.core.data.analysis.SelectionResponseDto
import com.dong.remna.core.data.analysis.SwitchKindDto
import com.dong.remna.core.data.analysis.TaskBodyDto
import com.dong.remna.core.data.analysis.VocabularyCardDto
import com.dong.remna.core.data.billing.GooglePurchaseDto
import com.dong.remna.core.data.billing.PurchasePlanDto
import com.dong.remna.core.data.feedback.FeedbackDto
import com.dong.remna.core.data.library.AnkiNoteLinkDto
import com.dong.remna.core.data.library.CalendarEventLinkDto
import com.dong.remna.core.data.library.SavedItemEnvelopeDto
import com.dong.remna.core.data.usage.ScanUsageDto
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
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
     * - It sits behind a repository, because it may later change to submit-and-poll or a split
     *   upload (`nestjs-backend/CLAUDE.md`). Code above `data` must not depend on it being a
     *   single blocking call.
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
     *
     * A user with no scan left this week gets 429 `SCAN_LIMIT_REACHED`. The server saves nothing
     * then.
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
    suspend fun finalizeCalendar(@Path("id") analysisId: String, @Body body: FinalizeCalendarDto): FinalizeEnvelopeDto

    /**
     * `POST /analyses/{id}/selection` — the typed-word fallback, vocabulary only.
     *
     * **Tapping a candidate that is already listed must not call this.** That candidate's card
     * arrived with the analyze answer, so selecting it is a local write; sending it here would pay
     * for a model call that changes nothing.
     *
     * The answer is its own envelope ([SelectionResponseDto]), not the analyze one, and it carries
     * the whole draft back: the typed word appended as a candidate with `origin: "typed"`, and
     * `selectedTerm` set. A term the server cannot define is 422 `TERM_NOT_DEFINABLE`.
     */
    @POST("analyses/{id}/selection")
    suspend fun selectTerm(@Path("id") analysisId: String, @Body body: SelectTermDto): SelectionResponseDto

    /**
     * `POST /analyses/{id}/kind` — move the draft to another kind.
     *
     * The answer is the analyze envelope with `outcome: "draft"`, now of the kind that was asked for.
     * The server runs the model at most once per kind for one screenshot, so this can block as long
     * as [analyze] does: **call it through the [AnalyzeClient] API**, never the shared one.
     *
     * Asking for the kind the draft is already on changes nothing and answers that draft, which is
     * what makes it safe to send again after a lost response. A screenshot with nothing of the kind
     * is 422 `KIND_NOT_FOUND`, and the draft on the server stays as it was.
     *
     * A switch that needs the model costs a scan. With no scan left it is 429
     * `SCAN_LIMIT_REACHED`, and the draft on the server stays as it was.
     */
    @POST("analyses/{id}/kind")
    suspend fun switchKind(@Path("id") analysisId: String, @Body body: SwitchKindDto): AnalyzeResponseDto

    /**
     * `POST /analyses/{id}/finalize` — the vocabulary half. Same path as [finalizeCalendar], a
     * different body, so Retrofit needs a different method name.
     *
     * The body is the reviewed card and nothing else; `sourceSentence` comes from the stored draft.
     * There is no reservation step to do first: vocabulary goes straight from draft to confirmed.
     * Like the calendar one it is idempotent — an analysis that already has an item answers with
     * that item.
     */
    @POST("analyses/{id}/finalize")
    suspend fun finalizeVocabulary(@Path("id") analysisId: String, @Body body: VocabularyCardDto): FinalizeEnvelopeDto

    /**
     * Confirms a place draft. The same path as the two calls above: the server reads the kind of
     * the draft and expects the body of that kind.
     *
     * The body is the place as the user reviewed it. The server stores those values and does not
     * read its own draft, because the user can change every field and can choose another place.
     * It is idempotent like the others: an analysis that already has an item answers with it.
     */
    @POST("analyses/{id}/finalize")
    suspend fun finalizePlace(@Path("id") analysisId: String, @Body body: PlaceBodyDto): FinalizeEnvelopeDto

    /**
     * Confirms a contact draft, like [finalizePlace]. A phone or an email the server refuses comes
     * back in `fieldErrors` under the number of its row, for example `phones.1`.
     */
    @POST("analyses/{id}/finalize")
    suspend fun finalizeContact(@Path("id") analysisId: String, @Body body: ContactBodyDto): FinalizeEnvelopeDto

    /** Confirms a task draft, like [finalizePlace]. The server adds the time zone of its draft. */
    @POST("analyses/{id}/finalize")
    suspend fun finalizeTask(@Path("id") analysisId: String, @Body body: TaskBodyDto): FinalizeEnvelopeDto

    /** Confirms a reminder draft, like [finalizeTask]. */
    @POST("analyses/{id}/finalize")
    suspend fun finalizeReminder(@Path("id") analysisId: String, @Body body: ReminderBodyDto): FinalizeEnvelopeDto

    /**
     * Confirms a note draft, like [finalizePlace]. A link the server refuses comes back in
     * `fieldErrors` under the number of its row, for example `links.1`.
     */
    @POST("analyses/{id}/finalize")
    suspend fun finalizeNote(@Path("id") analysisId: String, @Body body: NoteBodyDto): FinalizeEnvelopeDto

    /**
     * `GET /items` — the library, every kind in one call.
     *
     * Answers an array of `existing_item` envelopes ordered by `createdAt` descending, with **no**
     * `screenshot` key: the backend issues an access token only on a single-item read
     * (`ScreenshotAccessService.issue`), which is why the list cannot show thumbnails.
     *
     * There is no paging. The array grows with everything the user has ever saved, which is fine
     * for a single-user local backend and would be a breaking change to fix later.
     */
    @GET("items")
    suspend fun items(): List<SavedItemEnvelopeDto>

    /**
     * `GET /items/{id}` — one saved item, with a freshly minted screenshot token.
     *
     * **Every call rotates that token** and overwrites the stored hash, so the previous one stops
     * working immediately. Reading the same item twice while an image is loading makes that image
     * answer 403. Call it once per screen.
     *
     * A missing item is 404 `ITEM_NOT_FOUND`, whatever kind it was.
     */
    @GET("items/{id}")
    suspend fun item(@Path("id") id: String): SavedItemEnvelopeDto

    /**
     * `DELETE /items/{id}` — answers 204 with no body, **including for an id that does not exist**.
     * There is no 404 here, so the caller cannot tell "deleted it" from "it was never there" and
     * should not try to.
     *
     * Server-side this is a hard delete and wider than it looks: the screenshot row cascades onto
     * the item and onto the analysis it came from, and the stored file is removed from disk.
     */
    @DELETE("items/{id}")
    suspend fun deleteItem(@Path("id") id: String)

    /**
     * `PUT /items/{id}/anki-note` — vocabulary only. Tells the backend which Anki note holds a
     * saved word. Answers 204 with no body.
     *
     * No body on purpose: an item answer would rotate the screenshot token, and the word screen
     * that sends this still shows a picture with the old one. The caller already has the item and
     * copies the note id into it.
     *
     * Idempotent, so it is safe to send again after a lost answer. 409 `ANKI_NOTE_ALREADY_LINKED`
     * when another saved word of this user has that note.
     */
    @PUT("items/{id}/anki-note")
    suspend fun linkAnkiNote(@Path("id") id: String, @Body body: AnkiNoteLinkDto)

    /**
     * `PUT /items/{id}/calendar-event` — task and reminder only. Tells the backend which Android
     * calendar event holds a saved task or reminder. Answers 204 with no body, for the reason of
     * [linkAnkiNote]. Idempotent. A new event id replaces the old one.
     */
    @PUT("items/{id}/calendar-event")
    suspend fun linkCalendarEvent(@Path("id") id: String, @Body body: CalendarEventLinkDto)

    /**
     * `GET /me/usage` — the plan, and the scans of this week: `{plan, used, limit, resetsAt}`.
     * `resetsAt` is the next Monday 00:00 UTC.
     */
    @GET("me/usage")
    suspend fun usage(): ScanUsageDto

    /**
     * `POST /feedback` — a message and its category (`bug`, `enhancement`, `other`) from Help &
     * feedback. Answers 204 with no body.
     *
     * A message that is empty or longer than 2,000 characters is 400 `INVALID_FEEDBACK` with
     * `fieldErrors.message`; an invalid category has `fieldErrors.category`.
     * More than 5 messages in 24 hours is 429 `RATE_LIMITED`.
     */
    @POST("feedback")
    suspend fun sendFeedback(@Body body: FeedbackDto)

    /**
     * `POST /billing/google/purchases` — a Google Play purchase token. The answer is the plan of
     * the user after the server checked the purchase with Google: `{plan}`.
     *
     * Idempotent: the same token can be sent again. 400 `INVALID_PURCHASE` for a token Google does
     * not know. 409 `PURCHASE_OF_ANOTHER_ACCOUNT` when the purchase belongs to another user. 409
     * `PURCHASE_PENDING` while Google has not finished the payment. 503 `BILLING_UNAVAILABLE` when
     * the server cannot reach Google.
     */
    @POST("billing/google/purchases")
    suspend fun registerGooglePurchase(@Body body: GooglePurchaseDto): PurchasePlanDto
}
