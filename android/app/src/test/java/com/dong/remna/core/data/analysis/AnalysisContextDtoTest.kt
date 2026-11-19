package com.dong.remna.core.data.analysis

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The `context` part of an analyze request, as text.
 *
 * The server counts no scan for an onboarding sample only when the context says `"sample": true`.
 * A missing key would cost the new user one of three scans in the first minute, so the JSON is
 * checked here and not only the Kotlin value.
 */
class AnalysisContextDtoTest {

    /** Built exactly as NetworkModule builds it. */
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = true
        coerceInputValues = true
    }

    private val context = AnalysisContextDto(
        now = "2026-10-14T03:15:30.123Z",
        timeZone = "Asia/Ho_Chi_Minh",
        locale = "en-US",
        language = "vi",
    )

    @Test
    fun `a sample has the key with the value true`() {
        assertEquals(
            """{"now":"2026-10-14T03:15:30.123Z","timeZone":"Asia/Ho_Chi_Minh","locale":"en-US","language":"vi","sample":true}""",
            json.encodeToString(AnalysisContextDto.serializer(), context.copy(sample = true)),
        )
    }

    /** The same keys as before the sample field existed, plus the app language. */
    @Test
    fun `a real screenshot has no sample key`() {
        assertEquals(
            """{"now":"2026-10-14T03:15:30.123Z","timeZone":"Asia/Ho_Chi_Minh","locale":"en-US","language":"vi"}""",
            json.encodeToString(AnalysisContextDto.serializer(), context),
        )
    }

    /** A `Json` that writes default values still sends `true` for a sample. */
    @Test
    fun `a sample is true also when default values are written`() {
        val withDefaults = Json(json) { encodeDefaults = true }

        val sample = withDefaults.encodeToString(AnalysisContextDto.serializer(), context.copy(sample = true))

        assertEquals(true, sample.contains(""""sample":true"""))
    }
}
