package com.dong.remna.core.ui.anki

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import com.dong.remna.core.domain.anki.ANKI_PERMISSION

/**
 * The system dialog for the AnkiDroid permission. Same form as the calendar request in
 * `core/ui/calendar/CalendarPermission.kt`.
 *
 * `canAskAgain` is read after the answer. False after a refusal means Android will not show the
 * dialog again, and only the system settings can turn the permission on.
 *
 * @return call it to open the dialog.
 */
@Composable
internal fun rememberAnkiPermissionRequest(onResult: (granted: Boolean, canAskAgain: Boolean) -> Unit): () -> Unit {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val canAskAgain = activity != null &&
            ActivityCompat.shouldShowRequestPermissionRationale(activity, ANKI_PERMISSION)
        onResult(granted, canAskAgain)
    }
    return remember(launcher) { { launcher.launch(ANKI_PERMISSION) } }
}

internal fun Context.findActivity(): Activity? {
    var current = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

/** The page of this app in the system settings, where the user can turn a blocked permission on. */
internal fun Context.openAppSettings() {
    startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}

/** The store page of AnkiDroid. A phone with no store app opens the same page in the browser. */
internal fun Context.openAnkiDroidInStore() {
    fun view(uri: String) = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        startActivity(view("market://details?id=$ANKI_DROID_PACKAGE"))
    } catch (_: ActivityNotFoundException) {
        try {
            startActivity(view("https://play.google.com/store/apps/details?id=$ANKI_DROID_PACKAGE"))
        } catch (_: ActivityNotFoundException) {
            // No store and no browser. The dialog text already says what to install.
        }
    }
}

private const val ANKI_DROID_PACKAGE = "com.ichi2.anki"
