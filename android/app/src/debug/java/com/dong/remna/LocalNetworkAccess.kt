package com.dong.remna

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

/**
 * Asks for `ACCESS_LOCAL_NETWORK`, the grant a debug build needs to reach the NestJS backend on
 * this machine's LAN (or 10.0.2.2 on an emulator). targetSdk 37 drops those connections without it
 * and raises no `SecurityException` — OkHttp reports a `SocketTimeoutException` instead, which
 * reads like a backend that is not running. The permission itself is declared in
 * `src/debug/AndroidManifest.xml`.
 *
 * This is a debug source set twin rather than a `BuildConfig.DEBUG` branch. A "find and connect to
 * nearby devices" dialog on first launch is a poor first impression for an app whose pitch is
 * "share a screenshot", so the request must be impossible in a shipping build, not merely skipped
 * at runtime: `src/release` holds a no-op of the same signature, and the request never reaches a
 * release binary to be run by accident.
 *
 * Call from `onCreate` — registering an activity result launcher once the activity is STARTED
 * throws.
 */
internal fun ComponentActivity.requestLocalNetworkAccessIfNeeded() {
    val permission = Manifest.permission.ACCESS_LOCAL_NETWORK
    if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
        return
    }
    registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* The next call to the backend uses whatever the user chose. */ }
        .launch(permission)
}
