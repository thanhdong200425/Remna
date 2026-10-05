package com.dong.remna.core.data.network

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.testing.FakeConnectivityChecker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException

/**
 * This is the one place in the app that reads a status code, so it is the one place these mappings
 * can be got wrong. Everything above the data layer trusts it completely.
 */
class ApiCallTest {
    private val connectivity = FakeConnectivityChecker()

    private suspend fun <T> call(block: suspend () -> T) = apiCall(connectivity, block)

    private fun httpException(status: Int, body: String, retryAfter: String? = null): HttpException {
        val responseBody = body.toResponseBody("application/json".toMediaType())
        val raw = okhttp3.Response.Builder()
            .request(okhttp3.Request.Builder().url("http://localhost/").build())
            .protocol(okhttp3.Protocol.HTTP_1_1)
            .code(status)
            .message("error")
            .body(responseBody)
            .apply { if (retryAfter != null) header("Retry-After", retryAfter) }
            .build()
        return HttpException(Response.error<Any>(responseBody, raw))
    }

    @Test
    fun `success wraps the value`() = runTest {
        assertEquals(AppResult.Success("ok"), call { "ok" })
    }

    /** The envelope every route raised through AnalysisApiException uses. */
    @Test
    fun `a Remna error keeps its code and message`() = runTest {
        val result = call<Unit> {
            throw httpException(
                422,
                """{"code":"UNSUPPORTED_SCREENSHOT","message":"No event or word in this screenshot."}""",
            )
        }

        assertEquals(
            AppResult.Failure(
                DomainError.Api(
                    status = 422,
                    code = "UNSUPPORTED_SCREENSHOT",
                    message = "No event or word in this screenshot.",
                ),
            ),
            result,
        )
    }

    /** `fieldErrors` is what the draft form rings its individual inputs from. */
    @Test
    fun `field errors survive the mapping`() = runTest {
        val result = call<Unit> {
            throw httpException(
                400,
                """
                {
                  "code": "INVALID_CALENDAR_DRAFT",
                  "message": "The draft is not valid.",
                  "fieldErrors": { "title": "Title is required.", "startTime": "Not a time." }
                }
                """.trimIndent(),
            )
        }

        assertEquals(
            AppResult.Failure(
                DomainError.Api(
                    status = 400,
                    code = "INVALID_CALENDAR_DRAFT",
                    message = "The draft is not valid.",
                    fieldErrors = mapOf("title" to "Title is required.", "startTime" to "Not a time."),
                ),
            ),
            result,
        )
    }

    /** Auth rate limits put the wait on the header, not in the JSON. */
    @Test
    fun `Retry-After is kept with the auth code`() = runTest {
        val result = call<Unit> {
            throw httpException(
                429,
                """{"code":"RATE_LIMITED","message":"Too many attempts. Try again later."}""",
                retryAfter = "90",
            )
        }

        assertEquals(
            AppResult.Failure(
                DomainError.Api(
                    status = 429,
                    code = "RATE_LIMITED",
                    message = "Too many attempts. Try again later.",
                    retryAfterSeconds = 90,
                ),
            ),
            result,
        )
    }

    /**
     * A failure NestJS raises for itself — a validation pipe, or a route that does not exist —
     * has no `code`, and its `message` may be an array rather than a string. Neither may crash.
     */
    @Test
    fun `a framework error with no code still maps`() = runTest {
        val result = call<Unit> { throw httpException(404, """{"message":"Cannot GET /api/nope","statusCode":404}""") }

        assertEquals(
            AppResult.Failure(DomainError.Api(status = 404, code = null, message = "Cannot GET /api/nope")),
            result,
        )
    }

    @Test
    fun `an unreadable body falls back to the HTTP message`() = runTest {
        val result = call<Unit> { throw httpException(500, "<html>gateway</html>") }

        val error = (result as AppResult.Failure).error as DomainError.Api
        assertEquals(500, error.status)
        assertEquals(null, error.code)
        assertTrue(error.message.isNotBlank())
    }

    @Test
    fun `a message that is not a string does not crash the parse`() = runTest {
        val result = call<Unit> { throw httpException(400, """{"code":"INVALID_TERM","message":["a","b"]}""") }

        val error = (result as AppResult.Failure).error as DomainError.Api
        assertEquals("INVALID_TERM", error.code)
        assertTrue(error.message.isNotBlank())
    }

    /** Backend down while the device is online: unreachable, not "no internet". */
    @Test
    fun `an IO failure while online is Unreachable`() = runTest {
        connectivity.online = true

        assertEquals(
            AppResult.Failure(DomainError.Unreachable),
            call<Unit> { throw SocketTimeoutException("timeout") },
        )
    }

    @Test
    fun `an IO failure while offline is Network`() = runTest {
        connectivity.online = false

        assertEquals(
            AppResult.Failure(DomainError.Network),
            call<Unit> { throw IOException("no route to host") },
        )
    }

    /**
     * Cancellation is not failure. The analyze call blocks for up to two minutes, so leaving the
     * screen mid-request is ordinary, and turning it into an error would put a message on screen
     * every time the user backed out.
     */
    @Test
    fun `cancellation propagates instead of becoming a failure`() = runTest {
        assertThrows(CancellationException::class.java) {
            kotlinx.coroutines.runBlocking {
                call<Unit> { throw CancellationException("left the screen") }
            }
        }
    }

    @Test
    fun `anything else is Unknown`() = runTest {
        val result = call<Unit> { error("bug") }

        assertTrue((result as AppResult.Failure).error is DomainError.Unknown)
    }
}
