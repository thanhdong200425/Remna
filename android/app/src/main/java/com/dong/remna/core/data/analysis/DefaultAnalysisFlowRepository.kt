package com.dong.remna.core.data.analysis

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.Dispatcher
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.common.RemnaDispatcher
import com.dong.remna.core.common.flatMap
import com.dong.remna.core.data.network.AnalyzeClient
import com.dong.remna.core.data.network.ConnectivityChecker
import com.dong.remna.core.data.network.RemnaApi
import com.dong.remna.core.data.network.apiCall
import com.dong.remna.core.datastore.AnalysisFlowDataStore
import com.dong.remna.core.datastore.emptyFlow
import com.dong.remna.core.domain.analysis.AnalysisFlowRepository
import com.dong.remna.core.domain.analysis.AnalyzeOutcome
import com.dong.remna.core.domain.analysis.PendingScreenshot
import com.dong.remna.core.domain.analysis.PersistedFlow
import com.dong.remna.core.domain.analysis.ScreenshotSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Port of the flow half of `expo/src/components/analysis-flow-provider.tsx`.
 *
 * There is no `MutableStateFlow` cache here, unlike the item repositories M3 will bring. The
 * DataStore file *is* the flow — it has to be, because it must survive process death — and holding
 * a second copy in memory would create two things that can disagree after a write fails.
 *
 * Every mutation runs under [writeLock]. The Expo provider gets away without one because JavaScript
 * is single-threaded; here a share intent arriving while Preview is mid-analyze is two coroutines
 * doing read-modify-write on the same file, and the loser would silently overwrite the winner.
 */
@Singleton
class DefaultAnalysisFlowRepository
@Inject
constructor(
    @param:AnalyzeClient private val analyzeApi: RemnaApi,
    private val api: RemnaApi,
    private val dataStore: AnalysisFlowDataStore,
    private val screenshots: ScreenshotCache,
    private val contextFactory: AnalysisContextFactory,
    private val connectivity: ConnectivityChecker,
    private val json: Json,
    @param:Dispatcher(RemnaDispatcher.IO) private val ioDispatcher: CoroutineDispatcher,
) : AnalysisFlowRepository {

    private val writeLock = Mutex()

    override val flow: Flow<PersistedFlow> = dataStore.flow

    override suspend fun setPendingScreenshot(source: ScreenshotSource): AppResult<Unit> = writeLock.withLock {
        // Staged before anything is discarded. A file Remna cannot read must cost the user a
        // message, not the draft they already had — which is the one ordering decision in this
        // method that the Expo version does not make, because there the copy happens in the
        // caller and a failure never reaches the provider at all.
        when (val staged = screenshots.stage(source)) {
            is AppResult.Failure -> staged

            is AppResult.Success -> {
                val current = dataStore.read()
                discard(current)
                dataStore.write(PersistedFlow(pendingScreenshot = staged.data))
            }
        }
    }

    override suspend fun analyze(): AppResult<AnalyzeOutcome> = writeLock.withLock {
        val current = dataStore.read()
        val screenshot = current.pendingScreenshot
            ?: return AppResult.Failure(DomainError.Unknown(IllegalStateException("No screenshot to analyze.")))

        upload(screenshot).flatMap { response -> response.toAnalyzeOutcome(json) }
            .flatMap { outcome -> store(outcome, current) }
    }

    override suspend fun reject(): AppResult<Unit> = writeLock.withLock {
        discard(dataStore.read())
        dataStore.clear()
    }

    private suspend fun store(outcome: AnalyzeOutcome, current: PersistedFlow): AppResult<AnalyzeOutcome> {
        val written = when (outcome) {
            is AnalyzeOutcome.Draft -> dataStore.write(current.copy(analysis = outcome.analysis))

            // Identical bytes were analyzed and confirmed before, so there is nothing left to
            // review and the staged copy is dead weight.
            is AnalyzeOutcome.ExistingItem -> {
                screenshots.delete(current.pendingScreenshot?.uri)
                dataStore.write(emptyFlow)
            }
        }
        return written.flatMap { AppResult.Success(outcome) }
    }

    private suspend fun upload(screenshot: PendingScreenshot): AppResult<AnalyzeResponseDto> {
        val file = screenshots.fileOf(screenshot)
            // The staged copy is gone: Android reclaimed the cache directory under storage
            // pressure, which it is entitled to do at any time. Reported as a copy failure because
            // that is what the user has to fix — pick the screenshot again.
            ?: return AppResult.Failure(DomainError.ScreenshotCopyFailed)

        val part = MultipartBody.Part.createFormData(
            "screenshot",
            screenshot.name,
            file.asRequestBody(screenshot.mimeType.wireValue.toMediaType()),
        )
        val context = json.encodeToString(AnalysisContextDto.serializer(), contextFactory.create())
            .toRequestBody(TEXT_PLAIN)

        return withContext(ioDispatcher) {
            apiCall(connectivity) {
                analyzeApi.analyze(
                    idempotencyKey = screenshot.idempotencyKey,
                    screenshot = part,
                    context = context,
                )
            }
        }
    }

    /**
     * The teardown half of the Expo provider's `setPendingScreenshot` and `reject`: cancel the
     * draft server-side, then delete the staged file.
     *
     * **One step is missing and it is the important one.** Deleting the pending Android calendar
     * event comes first in that sequence, and it lands with M2 together with the
     * `CalendarContract` integration that can delete it. Nothing in M1 writes a
     * `pendingFinalization`, so the gap is not reachable yet — but it is the difference between a
     * clean reset and an event stranded in the user's calendar, so it is called out here rather
     * than left to be noticed.
     */
    private suspend fun discard(current: PersistedFlow) {
        current.analysis?.let { analysis -> cancelDraft(analysis.analysisId) }
        screenshots.delete(current.pendingScreenshot?.uri)
    }

    /**
     * A failed cancel does not stop the reset.
     *
     * The alternative is worse: the user rejected this draft, and refusing to clear it would leave
     * them staring at work they have already thrown away because a request they never made did not
     * go through. The server purges an unconfirmed draft within 24 hours on its own
     * (`DRAFT_LIFETIME_MS` in `analysis.service.ts`), so the cost of giving up here is a row that
     * expires by itself.
     */
    private suspend fun cancelDraft(analysisId: String) {
        withContext(ioDispatcher) { apiCall(connectivity) { api.cancelAnalysis(analysisId) } }
    }

    private companion object {
        /**
         * The `context` part is a form field carrying JSON text, not a JSON request body. The
         * backend reads it with `@Body('context')` and calls `JSON.parse` itself.
         */
        val TEXT_PLAIN = "text/plain".toMediaType()
    }
}
