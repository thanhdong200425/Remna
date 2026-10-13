package com.dong.remna.core.domain.note

import kotlinx.serialization.Serializable

/**
 * The note of a screenshot: a title, the text, and its links. The fields are those of
 * `note.schemas.ts`, and this is also the wire shape of the draft.
 *
 * A screenshot gives one note, so there is no list of candidates as a place has. The user's edits
 * replace the values here.
 *
 * A note needs a [text] or a link. The [title] can be empty: the library then shows the first
 * line of the text.
 */
@Serializable
data class NoteDraft(val title: String? = null, val text: String? = null, val links: List<String> = emptyList())

/** The fields of the review screen. A link is one row of the list, like a phone of a contact. */
sealed interface NoteField {
    data object Title : NoteField

    data object Text : NoteField

    data class Link(val index: Int) : NoteField
}
