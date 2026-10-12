package com.dong.remna.core.common

import com.dong.remna.core.domain.place.PlaceCard
import com.dong.remna.core.domain.place.PlaceField

/**
 * The checks of a place before Save. The server runs the same ones (`place-draft.service.ts`) and
 * sends its own `fieldErrors`, so the messages are here in Kotlin, next to those of the event and
 * of the word, where the two sets of wording can be read side by side.
 *
 * A place needs a name or an address. The error is on the name, the first field of the screen.
 * The lengths are those of `place.schemas.ts`, measured before trimming, as the server does.
 */
fun validatePlaceCard(card: PlaceCard): Map<PlaceField, String> {
    val errors = mutableMapOf<PlaceField, String>()

    if (card.name.isNullOrBlank() && card.address.isNullOrBlank()) {
        errors[PlaceField.Name] = NAME_OR_ADDRESS_REQUIRED
    }
    PLACE_LIMITS.forEach { (field, limit) ->
        val value = when (field) {
            PlaceField.Name -> card.name
            PlaceField.Address -> card.address
            PlaceField.Note -> card.note
        }
        if (value != null && value.length > limit) errors[field] = "Keep this under $limit characters."
    }

    return errors
}

internal const val NAME_OR_ADDRESS_REQUIRED = "Add a name or an address."

internal val PLACE_LIMITS = mapOf(
    PlaceField.Name to 200,
    PlaceField.Address to 500,
    PlaceField.Note to 1_000,
)
