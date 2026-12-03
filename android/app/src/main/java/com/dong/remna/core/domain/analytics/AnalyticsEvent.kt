package com.dong.remna.core.domain.analytics

import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.billing.PlanId
import com.dong.remna.core.domain.onboarding.AcquisitionChannel
import com.dong.remna.core.domain.onboarding.OnboardingMilestone
import java.util.Locale

/** Private construction prevents arbitrary text (email, OCR, URLs, tokens) in events. */
class AnalyticsEvent private constructor(val name: String, val parameters: Map<String, String>) {
    enum class AuthMethod(val value: String) { Password("password"), EmailCode("email_code"), Google("google") }
    enum class Source(val value: String) { Share("share"), Picker("picker"), Sample("sample") }
    enum class PurchaseStage(val value: String) {
        Started("started"),
        Completed("completed"),
        Failed("failed"),
        Cancelled("cancelled"),
        Pending("pending"),
    }
    enum class RestoreStage(val value: String) { Started("started"), Completed("completed"), Failed("failed") }

    companion object {
        fun auth(method: AuthMethod, created: Boolean) = AnalyticsEvent(
            if (created) "sign_up" else "login",
            mapOf("method" to method.value),
        )
        fun screen(screen: AnalyticsScreen) = AnalyticsEvent(
            "screen_view",
            mapOf(
                "screen_name" to screen.value,
                "screen_class" to "RemnaCompose",
            ),
        )
        fun screenshot(source: Source) = AnalyticsEvent("screenshot_selected", mapOf("source" to source.value))
        fun analysisStarted() = AnalyticsEvent("analysis_started", emptyMap())
        fun analysisCompleted(kind: AnalysisKind, existing: Boolean) = AnalyticsEvent(
            "analysis_completed",
            mapOf(
                "kind" to kind.name.lowercase(Locale.ROOT),
                "outcome" to if (existing) "existing_item" else "draft",
            ),
        )
        fun analysisFailed(error: DomainError) =
            AnalyticsEvent("analysis_failed", mapOf("error_code" to safeErrorCode(error)))
        fun itemSaved(kind: AnalysisKind) =
            AnalyticsEvent("item_saved", mapOf("kind" to kind.name.lowercase(Locale.ROOT)))
        fun milestone(milestone: OnboardingMilestone) = AnalyticsEvent(
            "onboarding_milestone",
            mapOf(
                "milestone" to when (milestone) {
                    OnboardingMilestone.IntroSeen -> "intro_seen"
                    OnboardingMilestone.SamplePickerDone -> "sample_picker_done"
                    OnboardingMilestone.SampleTried -> "sample_tried"
                    OnboardingMilestone.ShareGuideSeen -> "share_guide_seen"
                    OnboardingMilestone.SharedFromAnotherApp -> "shared_from_another_app"
                    OnboardingMilestone.SavedOwnItem -> "saved_own_item"
                    OnboardingMilestone.ChecklistHidden -> "checklist_hidden"
                    OnboardingMilestone.AcquisitionAsked -> "acquisition_asked"
                },
            ),
        )

        /** The answer to "Where did you hear about Remnas?". Null means Skip. Never the typed text. */
        fun acquisitionAnswer(channel: AcquisitionChannel?) =
            AnalyticsEvent("acquisition_answer", mapOf("channel" to (channel?.value ?: "skipped")))

        /** The app asked Google Play for the review sheet. Play decides if the sheet really shows. */
        fun inAppReviewRequested() = AnalyticsEvent("in_app_review_requested", emptyMap())
        fun planSelected(plan: PlanId) = AnalyticsEvent("pro_plan_selected", mapOf("plan" to planValue(plan)))
        fun purchase(stage: PurchaseStage, plan: PlanId) =
            AnalyticsEvent("pro_purchase_${stage.value}", mapOf("plan" to planValue(plan)))
        fun restore(stage: RestoreStage, isPro: Boolean? = null) = AnalyticsEvent(
            "pro_restore_${stage.value}",
            if (stage == RestoreStage.Completed &&
                isPro != null
            ) {
                mapOf("is_pro" to if (isPro) "true" else "false")
            } else {
                emptyMap()
            },
        )
        private fun planValue(plan: PlanId) = when (plan) {
            PlanId.Monthly -> "monthly"
            PlanId.Yearly -> "yearly"
        }
        private fun safeErrorCode(error: DomainError): String = when (error) {
            DomainError.Network -> "offline"
            DomainError.Unreachable -> "unreachable"
            DomainError.ScreenshotCopyFailed -> "screenshot_copy_failed"
            is DomainError.Api -> error.code?.takeIf { it in analysisCodes } ?: "api_error"
            else -> "unknown"
        }
        private val analysisCodes =
            setOf(
                "UNSUPPORTED_SCREENSHOT",
                "UNREADABLE_SCREENSHOT",
                "ANALYSIS_TIMEOUT",
                "ANALYSIS_NOT_FOUND",
                "KIND_NOT_FOUND",
                "SCAN_LIMIT_REACHED",
                "RATE_LIMITED",
                "UNAUTHENTICATED",
            )
    }
}
