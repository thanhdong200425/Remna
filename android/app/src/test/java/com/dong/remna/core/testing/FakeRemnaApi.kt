package com.dong.remna.core.testing

import com.dong.remna.core.data.analysis.AnalyzeResponseDto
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
class FakeRemnaApi : RemnaApi {

    var analyzeResponse: AnalyzeResponseDto? = null
    var analyzeFailure: Throwable? = null
    var cancelFailure: Throwable? = null

    var analyzeCalls = 0
    val cancelledAnalysisIds = mutableListOf<String>()
    var lastIdempotencyKey: String? = null
    var lastContext: String? = null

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
        cancelledAnalysisIds += analysisId
        cancelFailure?.let { throw it }
    }

    private fun RequestBody.readText(): String = okio.Buffer().also { writeTo(it) }.readUtf8()

    companion object {
        fun httpError(status: Int, body: String): HttpException =
            HttpException(Response.error<Unit>(status, body.toResponseBody(JSON)))

        private val JSON = "application/json".toMediaType()
    }
}
