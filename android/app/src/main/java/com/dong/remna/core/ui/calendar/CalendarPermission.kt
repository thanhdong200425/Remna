package com.dong.remna.core.ui.calendar

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import com.dong.remna.core.ui.anki.findActivity

/**
 * Hands back a function that asks for the two calendar permissions. The event draft and the
 * screens of a saved task and reminder use it.
 *
 * A launcher rather than a one-shot effect, because **Try again has to ask again**. Re-reading the
 * grant is not enough: Android only changes it in response to a request or a trip to Settings, so a
 * button that merely re-checked would do nothing visible and look broken. Same shape as
 * `rememberScreenshotPicker` in intake, for the same reason.
 *
 * `shouldShowRequestPermissionRationale` is the only way to tell a refusal that can be asked again
 * from one Android will no longer show a dialog for, and it is only meaningful **after** a refusal —
 * which is why it is read in the result rather than before the request.
 */
@Composable
internal fun rememberCalendarPermissionRequest(onResult: (granted: Boolean, canAskAgain: Boolean) -> Unit): () -> Unit {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        val granted = grants.values.all { it }
        val canAskAgain = activity != null && CALENDAR_PERMISSIONS.any { permission ->
            ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
        }
        onResult(granted, canAskAgain)
    }

    return remember(launcher) { { launcher.launch(CALENDAR_PERMISSIONS) } }
}

private val CALENDAR_PERMISSIONS = arrayOf(
    android.Manifest.permission.READ_CALENDAR,
    android.Manifest.permission.WRITE_CALENDAR,
)
