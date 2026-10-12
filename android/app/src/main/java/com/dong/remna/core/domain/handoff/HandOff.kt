package com.dong.remna.core.domain.handoff

import com.dong.remna.core.domain.library.SavedItem
import java.net.URLEncoder

/**
 * What another app gets from a saved item: plain values, and no Android class.
 *
 * A screen asks an item for its hand-off and gives it to the launcher in `core/ui/handoff`, which
 * turns it into an Intent. The values are here so that a JVM test can check them, and so that the
 * launcher is the same code for every kind.
 *
 * A word is not here. It goes to AnkiDroid through a content provider, and it needs a deck and a
 * permission first, so it has its own code in `core/domain/anki`.
 */
sealed interface HandOff {
    /** One event in the calendar app of the phone. */
    data class CalendarEvent(val eventId: String) : HandOff

    /**
     * A search in a map app. [query] is the name and the address of a place, as a person would
     * type them. No app can add a place to a list in a map app, so a search is what Remnas gives.
     */
    data class MapSearch(val query: String) : HandOff

    /**
     * The "new contact" form of the Contacts app, with these values filled in. The user checks
     * them and saves the contact there, so Remnas needs no permission and cannot know the result.
     * The form takes at most three phones and three emails, which is also the limit of a contact
     * in Remnas.
     */
    data class NewContact(
        val name: String,
        val company: String?,
        val jobTitle: String?,
        val phones: List<String>,
        val emails: List<String>,
    ) : HandOff
}

/** The hand-off of this item, or null for a kind that has none. */
fun SavedItem.handOff(): HandOff? = when (this) {
    is SavedItem.Event -> HandOff.CalendarEvent(androidEventId)

    is SavedItem.Word -> null

    is SavedItem.Place -> HandOff.MapSearch(query = listOfNotNull(name, address).joinToString(", "))

    is SavedItem.Contact -> HandOff.NewContact(
        name = name,
        company = company,
        jobTitle = jobTitle,
        phones = phones,
        emails = emails,
    )
}

/**
 * The `geo:` link of a map search. Every map app takes it. `0,0` means "no position, use the
 * query".
 */
fun geoUri(query: String): String = "geo:0,0?q=" + percentEncoded(query)

/** The same search on the Google Maps website, for a phone with no map app. */
fun mapsWebUrl(query: String): String = "https://www.google.com/maps/search/?api=1&query=" + percentEncoded(query)

/**
 * [text] for a link. `URLEncoder` writes a space as `+`, which is the form of a web form and not
 * of a link: some map apps would search for a real plus sign. `%20` is right in both links.
 */
private fun percentEncoded(text: String): String = URLEncoder.encode(text, Charsets.UTF_8.name()).replace("+", "%20")
