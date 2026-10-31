package com.dong.remna.core.domain.analytics

import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.analysis.AnalysisKind
import org.junit.Assert.assertEquals
import org.junit.Test

class AnalyticsEventTest {
    @Test
    fun `unrecognized external error codes and messages never reach analytics`() {
        val event = AnalyticsEvent.analysisFailed(DomainError.Api(500, "private@example.com", "private content"))
        assertEquals(mapOf("error_code" to "api_error"), event.parameters)
        val known = AnalyticsEvent.analysisFailed(DomainError.Api(422, "UNREADABLE_SCREENSHOT", "private content"))
        assertEquals(mapOf("error_code" to "UNREADABLE_SCREENSHOT"), known.parameters)
    }

    @Test
    fun `analytics failure cannot change a product action`() {
        val broken = AnalyticsTracker { error("SDK failure") }
        broken.track(AnalyticsEvent.itemSaved(AnalysisKind.Note))
    }
}
