package com.dong.remna.core.domain.analytics

/** Only approved, structured metadata crosses this boundary. Never pass user content. */
fun interface AnalyticsTracker {
    fun log(event: AnalyticsEvent)

    /**
     * The user property `app_language`: `"en"` or `"vi"` (an [com.dong.remna.core.domain.language.AppLanguage]
     * tag), never anything else. It lets reports compare Vietnamese and English users.
     */
    fun setAppLanguage(tag: String) {}

    companion object {
        val None = AnalyticsTracker { }
    }
}

/** Analytics must never change the result of a product action. */
fun AnalyticsTracker.track(event: AnalyticsEvent) {
    try {
        log(event)
    } catch (_: Exception) {
        // Do not log the event or exception: future SDK errors may contain private data.
    }
}
