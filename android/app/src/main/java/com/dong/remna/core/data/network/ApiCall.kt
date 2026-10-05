package com.dong.remna.core.data.network

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.HttpException
import java.io.IOException

/**
 * The single place HTTP failure becomes [DomainError].
 *
 * Everything the Expo app did on a rejected `fetch` happens here: a request with no response is
 * classified with [ConnectivityChecker] (offline vs unreachable), and a server-reported failure
 * keeps the backend's own `code`, `message` and `fieldErrors`. Because it is the only place that
 * inspects a status code, no repository, use case, or ViewModel ever has to.
 *
 * Call it from inside `withContext(ioDispatcher)`: reading an error body blocks.
 */
suspend fun <T> apiCall(connectivity: ConnectivityChecker, block: suspend () -> T): AppResult<T> = try {
    AppResult.Success(block())
} catch (e: CancellationException) {
    // Never swallowed. A canceled coroutine is not a failed request — turning this into a
    // Failure would make a ViewModel show an error every time the user leaves a screen
    // mid-request, and the analyze call is one the user can sit in front of for two minutes.
    throw e
} catch (e: HttpException) {
    AppResult.Failure(e.toDomainError())
} catch (e: IOException) {
    // No HTTP response. The exception type cannot tell airplane mode from a dead backend —
    // ConnectivityManager can.
    AppResult.Failure(
        if (connectivity.hasValidatedInternet()) DomainError.Unreachable else DomainError.Network,
    )
} catch (e: Throwable) {
    AppResult.Failure(DomainError.Unknown(e))
}

/**
 * Status code plus raw error body to [DomainError]. The one place either is inspected.
 *
 * Extracted from [apiCall] rather than inlined into it because not every call in this app will be a
 * Retrofit one — a screenshot fetched through Coil has no [HttpException] to unwrap, and its
 * failures must still become the same [DomainError] values by the same rules. Keeping one function
 * is what makes "map HTTP failures once" true for both paths.
 *
 * [fallbackMessage] is used only when the body carries no usable text of its own.
 */
fun httpFailureToDomainError(
    status: Int,
    body: String?,
    fallbackMessage: String,
    retryAfterSeconds: Long? = null,
): DomainError {
    val errorBody = parseErrorBody(body)
    return DomainError.Api(
        status = status,
        code = errorBody?.code,
        message = errorBody?.message ?: fallbackMessage,
        fieldErrors = errorBody?.fieldErrors.orEmpty(),
        retryAfterSeconds = retryAfterSeconds,
    )
}

private fun HttpException.toDomainError(): DomainError = httpFailureToDomainError(
    status = code(),
    body = runCatching { response()?.errorBody()?.string() }.getOrNull(),
    fallbackMessage = message(),
    // The auth contract puts the wait on the header, not in the JSON body. A non-numeric
    // Retry-After (an HTTP date) is ignored; this server sends a number of seconds.
    retryAfterSeconds = response()?.headers()?.get("Retry-After")?.trim()?.toLongOrNull(),
)

/**
 * Pulls the three fields out of a Remna error body.
 *
 * The envelope is `{ code, message, fieldErrors? }`, built by
 * `nestjs-backend/src/analysis/analysis-api.exception.ts`. A NestJS failure raised outside that
 * class — a validation pipe, or a route that does not exist — answers with the framework's own
 * `{ statusCode, message }` instead, which is why only `message` is assumed to be present and even
 * that is optional.
 */
private fun parseErrorBody(body: String?): ParsedErrorBody? {
    if (body.isNullOrBlank()) return null

    val json = runCatching { ErrorBodyJson.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: return null

    return ParsedErrorBody(
        code = json["code"]?.stringOrNull(),
        message = json["message"]?.stringOrNull(),
        fieldErrors = json["fieldErrors"]
            ?.let { element -> runCatching { element.jsonObject }.getOrNull() }
            ?.mapNotNull { (field, value) -> value.stringOrNull()?.let { field to it } }
            ?.toMap()
            .orEmpty(),
    )
}

private fun JsonElement.stringOrNull(): String? = runCatching { jsonPrimitive.contentOrNull }.getOrNull()

private data class ParsedErrorBody(val code: String?, val message: String?, val fieldErrors: Map<String, String>)

/** Lenient on purpose: an error body is untrusted shape, and failing to parse it must not throw. */
private val ErrorBodyJson = Json { ignoreUnknownKeys = true }
