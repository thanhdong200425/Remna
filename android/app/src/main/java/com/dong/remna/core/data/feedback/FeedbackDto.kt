package com.dong.remna.core.data.feedback

import kotlinx.serialization.Serializable

/** The body of `POST /feedback`. [appVersion] is like "1.0 (1)", [osVersion] like "Android 16". */
@Serializable
data class FeedbackDto(val message: String, val appVersion: String, val osVersion: String, val category: String)

/** Where a feedback message comes from. Built once in `FeedbackModule`, so a test can set it. */
data class AppBuildInfo(val appVersion: String, val osVersion: String)
