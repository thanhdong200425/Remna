package com.dong.remna.core.ui.handoff

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import com.dong.remna.core.domain.handoff.HandOff

/**
 * The intents to try for a hand-off, in order. The first one that an app accepts is used.
 *
 * It is a function of its own, so a test can read the intents and start no app.
 */
internal fun HandOff.intents(): List<Intent> = when (this) {
    // `NEW_TASK`: the calendar app opens as its own task, not inside the task of Remnas. The
    // screen did the same before this type existed.
    is HandOff.CalendarEvent -> listOf(
        Intent(Intent.ACTION_VIEW, Uri.withAppendedPath(CalendarContract.Events.CONTENT_URI, eventId))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}

/**
 * Opens the app that takes [handOff]. Returns false when no app on the phone does.
 *
 * Call it with the Activity, not with the application: an Activity can start a screen of another
 * app inside its own task, and Back from that screen then returns to Remnas.
 *
 * The start is inside `try`, and nothing asks the system first which apps exist. That check
 * (`resolveActivity`) needs a `<queries>` entry in the manifest on Android 11 and later. A start
 * needs none.
 */
internal fun Context.open(handOff: HandOff): Boolean = handOff.intents().any { intent ->
    try {
        startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        // An app has a screen for this intent, but it does not let other apps start it.
        false
    }
}
