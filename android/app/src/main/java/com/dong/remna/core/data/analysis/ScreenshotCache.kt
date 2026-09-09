package com.dong.remna.core.data.analysis

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.Dispatcher
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.common.RemnaDispatcher
import com.dong.remna.core.domain.analysis.PendingScreenshot
import com.dong.remna.core.domain.analysis.ScreenshotMimeType
import com.dong.remna.core.domain.analysis.ScreenshotSource
import com.dong.remna.core.domain.analysis.fileExtension
import com.dong.remna.core.domain.analysis.screenshotMimeTypeOf
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Remna's own copy of the screenshot being worked on. Port of `expo/src/lib/screenshot-intake.ts`.
 *
 * The copy is the whole point. A Share Sheet or Photo Picker `content://` comes with a grant that
 * dies with the process, so a flow restored after Android killed the app would hold a URI it can no
 * longer read — and the flow is designed to survive exactly that.
 *
 * An interface with an Android implementation beside it, the same split `ConnectivityChecker`
 * uses: the repository's tests need a fake, and a fake cannot open a `ContentResolver`.
 */
interface ScreenshotCache {
    /** Copies [source] into cache and mints its idempotency key, or says why it could not. */
    suspend fun stage(source: ScreenshotSource): AppResult<PendingScreenshot>

    /** Deletes a staged file. A file that is already gone is success, not an error. */
    suspend fun delete(uri: String?)

    /** The staged file behind [screenshot], for the multipart upload. Null when it has vanished. */
    fun fileOf(screenshot: PendingScreenshot): File?
}

@Singleton
class AndroidScreenshotCache
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    @param:Dispatcher(RemnaDispatcher.IO) private val ioDispatcher: CoroutineDispatcher,
) : ScreenshotCache {

    override suspend fun stage(source: ScreenshotSource): AppResult<PendingScreenshot> = withContext(ioDispatcher) {
        val uri = runCatching { source.uri.toUri() }.getOrNull()
            ?: return@withContext AppResult.Failure(DomainError.ScreenshotCopyFailed)

        // The sender's claim is checked first because it is the only thing a share intent
        // reliably carries; the ContentResolver is asked only when the claim is absent or is a
        // type Remna does not take, which is also how a picker result with a null mime resolves.
        val mimeType = screenshotMimeTypeOf(source.declaredMimeType)
            ?: screenshotMimeTypeOf(runCatching { context.contentResolver.getType(uri) }.getOrNull())
            ?: return@withContext AppResult.Failure(DomainError.UnsupportedScreenshotType)

        val idempotencyKey = UUID.randomUUID().toString()
        val name = "$idempotencyKey.${mimeType.fileExtension}"
        val destination = File(cacheDirectory(), name)

        runCatching { copy(uri, destination) }.fold(
            onSuccess = {
                AppResult.Success(
                    PendingScreenshot(
                        uri = Uri.fromFile(destination).toString(),
                        name = name,
                        mimeType = mimeType,
                        idempotencyKey = idempotencyKey,
                    ),
                )
            },
            onFailure = {
                // A half-written file is worse than none: the upload would send truncated bytes
                // and the backend would reject them as an unreadable image.
                destination.delete()
                AppResult.Failure(DomainError.ScreenshotCopyFailed)
            },
        )
    }

    override suspend fun delete(uri: String?) {
        if (uri.isNullOrBlank()) return
        withContext(ioDispatcher) { runCatching { fileAt(uri)?.delete() } }
    }

    override fun fileOf(screenshot: PendingScreenshot): File? = fileAt(screenshot.uri)?.takeIf { it.isFile }

    private fun copy(source: Uri, destination: File) {
        val input = context.contentResolver.openInputStream(source)
            ?: error("The screenshot could not be opened for reading.")
        input.use { bytes -> destination.outputStream().use(bytes::copyTo) }
    }

    private fun cacheDirectory(): File = File(context.cacheDir, CACHE_DIRECTORY).apply { mkdirs() }

    private fun fileAt(uri: String): File? = runCatching {
        val parsed = uri.toUri()
        if (parsed.scheme == null || parsed.scheme == "file") File(requireNotNull(parsed.path)) else null
    }.getOrNull()

    private companion object {
        /** The Expo app writes into `remna-calendar`; this name outlives the calendar-only slice. */
        const val CACHE_DIRECTORY = "screenshots"
    }
}
