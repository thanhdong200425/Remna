package com.dong.remna.core.common

import com.dong.remna.core.domain.place.PlaceCard
import com.dong.remna.core.domain.place.PlaceField

/**
 * The checks of a place before Save. The server runs the same ones (`place-draft.service.ts`) and
 * sends its own `fieldErrors`. The messages are the server's, as [FieldMessage] values like those
 * of the event and of the word.
 *
 * A place needs a name or an address. The error is on the name, the first field of the screen.
 * The lengths are those of `place.schemas.ts`, measured before trimming, as the server does.
 */
fun validatePlaceCard(card: PlaceCard): Map<PlaceField, FieldMessage> {
    val errors = mutableMapOf<PlaceField, FieldMessage>()

    if (card.name.isNullOrBlank() && card.address.isNullOrBlank()) {
        errors[PlaceField.Name] = FieldMessage.Key.NameOrAddressRequired
    }
    PLACE_LIMITS.forEach { (field, limit) ->
        val value = when (field) {
            PlaceField.Name -> card.name
            PlaceField.Address -> card.address
            PlaceField.Note -> card.note
        }
        if (value != null && value.length > limit) errors[field] = FieldMessage.TooLong(limit)
    }

    return errors
}

internal val PLACE_LIMITS = mapOf(
    PlaceField.Name to 200,
    PlaceField.Address to 500,
    PlaceField.Note to 1_000,
)
