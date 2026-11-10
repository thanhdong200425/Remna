package com.dong.remna.core.ui.handoff

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent

/**
 * Opens the web page [url] in a Custom Tab. Returns false when no app on the phone can open it.
 *
 * - The page opens over the app, in the task of Remnas. Back closes the tab and returns to the
 *   screen that opened it.
 * - The tab shows the title of the page. It keeps the colors of the browser.
 * - A browser with no Custom Tabs opens the page as a normal page.
 *
 * Use it for the pages of Remnas, like the privacy policy. The link of a saved note is a hand-off
 * to another app on purpose, so it uses `HandOff.OpenLink` and [open].
 *
 * Call it with the Activity, not with the application. The intent has no `NEW_TASK`, and the
 * application cannot start a screen without it.
 */
internal fun Context.openCustomTab(url: String): Boolean = try {
    CustomTabsIntent.Builder()
        .setShowTitle(true)
        .build()
        .launchUrl(this, Uri.parse(url))
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    // An app has a screen for this intent, but it does not let other apps start it.
    false
}
