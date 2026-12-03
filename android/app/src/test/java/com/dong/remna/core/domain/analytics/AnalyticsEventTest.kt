package com.dong.remna.core.domain.analytics

import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.onboarding.AcquisitionChannel
import com.dong.remna.core.domain.onboarding.OnboardingMilestone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    /** GA4 reads these exact values. A rename of an enum value must not change them. */
    @Test
    fun `acquisition answers send a fixed channel value, and Skip sends skipped`() {
        assertEquals("acquisition_answer", AnalyticsEvent.acquisitionAnswer(AcquisitionChannel.HackerNews).name)
        assertEquals(
            mapOf("channel" to "hacker_news"),
            AnalyticsEvent.acquisitionAnswer(AcquisitionChannel.HackerNews).parameters,
        )
        assertEquals(mapOf("channel" to "other"), AnalyticsEvent.acquisitionAnswer(AcquisitionChannel.Other).parameters)
        assertEquals(mapOf("channel" to "skipped"), AnalyticsEvent.acquisitionAnswer(null).parameters)
    }

    @Test
    fun `every channel value is lowercase snake case and unique`() {
        val values = AcquisitionChannel.entries.map { it.value }
        assertEquals(values.size, values.toSet().size)
        values.forEach { assertTrue(it, Regex("[a-z_]+").matches(it)) }
    }

    @Test
    fun `the review request event has no parameters`() {
        val event = AnalyticsEvent.inAppReviewRequested()
        assertEquals("in_app_review_requested", event.name)
        assertEquals(emptyMap<String, String>(), event.parameters)
    }

    @Test
    fun `the acquisition milestone has its own name`() {
        assertEquals(
            mapOf("milestone" to "acquisition_asked"),
            AnalyticsEvent.milestone(OnboardingMilestone.AcquisitionAsked).parameters,
        )
    }
}
