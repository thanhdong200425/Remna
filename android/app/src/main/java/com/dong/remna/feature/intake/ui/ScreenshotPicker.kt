package com.dong.remna.feature.intake.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.dong.remna.core.domain.analysis.ScreenshotSource

/**
 * The in-app way to pick a screenshot: Android's Photo Picker.
 *
 * No `READ_MEDIA_IMAGES` permission and no rationale UI, because the picker runs in a separate
 * process and hands back a grant for the one image the user chose — the app never gets to look at
 * the library. That is why it is the only in-app path Remna offers.
 *
 * The result carries no MIME type of its own, so [ScreenshotSource.declaredMimeType] is left null
 * and the data layer asks the `ContentResolver`.
 *
 * @return a function to call when the user asks to choose a screenshot.
 */
@Composable
fun rememberScreenshotPicker(onPicked: (ScreenshotSource) -> Unit): () -> Unit {
    val currentOnPicked by rememberUpdatedState(onPicked)
    val launcher = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        // Null means the user backed out of the picker, which is not a failure and needs no message.
        if (uri != null) currentOnPicked(ScreenshotSource(uri = uri.toString()))
    }
    val request = remember { PickVisualMediaRequest(PickVisualMedia.ImageOnly) }
    return remember(launcher, request) { { launcher.launch(request) } }
}
