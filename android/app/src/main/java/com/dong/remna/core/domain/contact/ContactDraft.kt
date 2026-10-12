package com.dong.remna.core.domain.contact

import kotlinx.serialization.Serializable

/**
 * The fields of a contact, as the user edits them. A contact needs a [name], and one phone or one
 * email, to be saved. It holds at most [MAX_VALUES] phones and [MAX_VALUES] emails.
 *
 * A row of [phones] or [emails] can be an empty text while the user edits: the review screen
 * shows one field per row, and an emptied field stays in its place. The server drops the empty
 * rows when it saves the contact.
 */
@Serializable
data class ContactCard(
    val name: String? = null,
    val company: String? = null,
    val jobTitle: String? = null,
    val phones: List<String> = emptyList(),
    val emails: List<String> = emptyList(),
) {
    companion object {
        /** The most phones, and the most emails, of one contact. The Contacts form takes three. */
        const val MAX_VALUES = 3
    }
}

/**
 * One editable field of a contact, used as the key of a validation error map. A phone and an
 * email carry the number of their row, because each row has its own field on the screen.
 */
sealed interface ContactField {
    data object Name : ContactField

    data object Company : ContactField

    data object JobTitle : ContactField

    data class Phone(val index: Int) : ContactField

    data class Email(val index: Int) : ContactField
}

/**
 * A contact draft: 1 to 5 contacts, the main one first. It works like
 * [com.dong.remna.core.domain.place.PlaceDraft]: [selected] is the contact the review screen
 * shows, and an edit replaces that contact only.
 */
@Serializable
data class ContactDraft(val candidates: List<ContactCard>, val selected: Int = 0) {
    init {
        require(candidates.isNotEmpty()) { "A contact draft needs a contact." }
    }

    /** The contact on the review screen. An index outside the list gives the first contact. */
    val card: ContactCard get() = candidates.getOrElse(selected) { candidates.first() }

    /** The same draft with another contact on the review screen. */
    fun select(index: Int): ContactDraft = copy(selected = index.coerceIn(candidates.indices))

    /** The same draft with [card] in the place of the selected one. */
    fun withCard(card: ContactCard): ContactDraft {
        val index = selected.coerceIn(candidates.indices)
        return copy(candidates = candidates.toMutableList().also { it[index] = card }, selected = index)
    }
}
