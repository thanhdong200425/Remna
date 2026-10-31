package com.dong.remna.core.ui.handoff

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.provider.ContactsContract
import com.dong.remna.core.domain.handoff.HandOff
import com.dong.remna.core.domain.handoff.geoUri
import com.dong.remna.core.domain.handoff.mapsWebUrl

/**
 * The intents to try for a hand-off, in order. The first one that an app accepts is used.
 *
 * It is a function of its own, so a test can read the intents and start no app.
 */
internal fun HandOff.intents(): List<Intent> = when (this) {
    // Always use the published id, also in debug (whose application id ends in `.debug`).
    // Google Play handles the first intent; a phone without it can use the web listing.
    HandOff.PlayStoreReview -> listOf(
        Intent(Intent.ACTION_VIEW, Uri.parse(PLAY_STORE_URL))
            .setPackage("com.android.vending")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        Intent(Intent.ACTION_VIEW, Uri.parse(PLAY_STORE_URL))
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )

    // `NEW_TASK`: the calendar app opens as its own task, not inside the task of Remnas. The
    // screen did the same before this type existed.
    is HandOff.CalendarEvent -> listOf(
        Intent(Intent.ACTION_VIEW, Uri.withAppendedPath(CalendarContract.Events.CONTENT_URI, eventId))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )

    // The map app first. The browser is the second try, for a phone with no map app. Both open as
    // their own task, like the calendar app.
    is HandOff.MapSearch -> listOf(geoUri(query), mapsWebUrl(query)).map { link ->
        Intent(Intent.ACTION_VIEW, Uri.parse(link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    // No `NEW_TASK` here: the form opens inside the task of Remnas, and with
    // `finishActivityOnSaveCompleted` it closes after Save. The user is then back on the saved
    // contact in Remnas, and not on a screen of the Contacts app.
    is HandOff.NewContact -> listOf(
        Intent(ContactsContract.Intents.Insert.ACTION).apply {
            type = ContactsContract.RawContacts.CONTENT_TYPE
            putExtra(ContactsContract.Intents.Insert.NAME, name)
            company?.let { putExtra(ContactsContract.Intents.Insert.COMPANY, it) }
            jobTitle?.let { putExtra(ContactsContract.Intents.Insert.JOB_TITLE, it) }
            PHONE_SLOTS.zip(phones).forEach { (slot, phone) -> putExtra(slot, phone) }
            EMAIL_SLOTS.zip(emails).forEach { (slot, email) -> putExtra(slot, email) }
            putExtra(FINISH_ON_SAVE, true)
        },
    )

    // The chooser always opens, also when the user once picked "always" for text: the right app
    // differs from one task to the next.
    is HandOff.ShareText -> listOf(
        Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            },
            null,
        ),
    )

    // `BROWSABLE` asks for an app that takes a link from outside, which is a browser or the app
    // of that website. The link is a web link: `openLinkOf` makes no other kind.
    is HandOff.OpenLink -> listOf(
        Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}

private const val PLAY_STORE_URL = "https://play.google.com/store/apps/details?id=com.dong.remnas"

/** The three places the form has for a phone, and for an email. A fourth value has no place. */
private val PHONE_SLOTS = listOf(
    ContactsContract.Intents.Insert.PHONE,
    ContactsContract.Intents.Insert.SECONDARY_PHONE,
    ContactsContract.Intents.Insert.TERTIARY_PHONE,
)
private val EMAIL_SLOTS = listOf(
    ContactsContract.Intents.Insert.EMAIL,
    ContactsContract.Intents.Insert.SECONDARY_EMAIL,
    ContactsContract.Intents.Insert.TERTIARY_EMAIL,
)

/**
 * Tells the contact form to close after Save and return to the app that opened it. The Contacts
 * apps of Android read this name; the platform has no constant for it.
 */
private const val FINISH_ON_SAVE = "finishActivityOnSaveCompleted"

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
