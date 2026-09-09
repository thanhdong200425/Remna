package com.dong.remna.feature.intake

import android.content.Intent
import android.net.Uri
import android.os.Build
import com.dong.remna.core.domain.analysis.ScreenshotSource

/**
 * Reads a Share Sheet payload out of an intent, or answers null when there is nothing to read.
 *
 * `app/handle-share.tsx` and `+native-intent.ts` disappear with this function: the Expo app needed a
 * redirect screen because its router owned intent resolution, while here `MainActivity` resolves the
 * intent and lands straight on Preview (PLAN.md → "Screen inventory").
 *
 * **Exactly one image.** `ACTION_SEND_MULTIPLE` is not declared in the manifest and not handled
 * here, because Remna turns one screenshot into one action; the Expo screen says the same thing in
 * words ("Share exactly one screenshot at a time"), and the cleaner answer on Android is to stay out
 * of the chooser for multi-image shares altogether.
 *
 * The declared type is passed along rather than trusted: `intent.type` can be a wildcard image
 * type the sending app filtered on rather than the file's real one, so the data layer re-resolves
 * it against the `ContentResolver` and only then decides whether Remna can read the file.
 */
fun Intent.sharedScreenshot(): ScreenshotSource? {
    if (action != Intent.ACTION_SEND) return null
    val uri = streamExtra() ?: return null
    return ScreenshotSource(uri = uri.toString(), declaredMimeType = type)
}

@Suppress("DEPRECATION")
private fun Intent.streamExtra(): Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
} else {
    getParcelableExtra(Intent.EXTRA_STREAM)
}
