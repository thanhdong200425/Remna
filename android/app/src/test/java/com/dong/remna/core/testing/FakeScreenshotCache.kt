package com.dong.remna.core.testing

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.data.analysis.ScreenshotCache
import com.dong.remna.core.domain.analysis.PendingScreenshot
import com.dong.remna.core.domain.analysis.ScreenshotMimeType
import com.dong.remna.core.domain.analysis.ScreenshotSource
import java.io.File

/**
 * An in-memory stand-in for the app cache. Hand-written, like every fake here:
 * `android/CLAUDE.md` rules out a mocking framework.
 *
 * [deleted] is the assertion that matters. Leaving a staged screenshot behind after a flow ends is
 * not a crash and not visible on screen — it is a private image sitting on disk after the user
 * believes they have thrown it away.
 */
class FakeScreenshotCache(private val backingFile: File? = null) : ScreenshotCache {

    var stageResult: AppResult<PendingScreenshot> = AppResult.Success(
        PendingScreenshot(
            uri = "file:///cache/screenshots/staged.png",
            name = "staged.png",
            mimeType = ScreenshotMimeType.Png,
            idempotencyKey = "11111111-1111-4111-8111-111111111111",
        ),
    )

    val staged = mutableListOf<ScreenshotSource>()
    val deleted = mutableListOf<String>()

    /** Set to false to act out Android reclaiming the cache directory between staging and upload. */
    var fileExists: Boolean = true

    override suspend fun stage(source: ScreenshotSource): AppResult<PendingScreenshot> {
        staged += source
        return stageResult
    }

    override suspend fun delete(uri: String?) {
        if (uri != null) deleted += uri
    }

    override fun fileOf(screenshot: PendingScreenshot): File? = backingFile.takeIf { fileExists }

    fun failStaging(error: DomainError) {
        stageResult = AppResult.Failure(error)
    }
}
