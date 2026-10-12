package com.dong.remna.core.domain.place

import kotlinx.serialization.Serializable

/**
 * The fields of a place, as the user edits them. A place needs a [name] or an [address] to be
 * saved; [note] is optional.
 *
 * Every field is nullable, also in a card the server sent: "Meet me at 12 Hang Bac" in a chat is a
 * place with no name.
 */
@Serializable
data class PlaceCard(val name: String? = null, val address: String? = null, val note: String? = null)

/** One editable field of a place, used as the key of a validation error map. */
enum class PlaceField {
    Name,
    Address,
    Note,
}

/**
 * A place draft: 1 to 5 places, the main one first.
 *
 * [selected] is the place the review screen shows. The server does not send it, so a new draft
 * starts on the first place. An edit replaces the selected place, so each place keeps its own
 * edits while the user looks at another one.
 *
 * A draft with no place cannot be built. The mapper and the flow store both decode with this
 * class, so an empty list from the server or from disk fails there and is handled as "no draft".
 */
@Serializable
data class PlaceDraft(val candidates: List<PlaceCard>, val selected: Int = 0) {
    init {
        require(candidates.isNotEmpty()) { "A place draft needs a place." }
    }

    /** The place on the review screen. An index outside the list gives the first place. */
    val card: PlaceCard get() = candidates.getOrElse(selected) { candidates.first() }

    /** The same draft with another place on the review screen. */
    fun select(index: Int): PlaceDraft = copy(selected = index.coerceIn(candidates.indices))

    /** The same draft with [card] in the place of the selected one. */
    fun withCard(card: PlaceCard): PlaceDraft {
        val index = selected.coerceIn(candidates.indices)
        return copy(candidates = candidates.toMutableList().also { it[index] = card }, selected = index)
    }
}
