package com.dong.remna.core.common

import com.dong.remna.core.domain.note.NOTE_LINK_LIMIT
import com.dong.remna.core.domain.note.NoteDraft
import com.dong.remna.core.domain.note.NoteField
import com.dong.remna.core.domain.note.isLink

/**
 * The checks of a note before Save. The server runs the same ones (`note-draft.service.ts`), and
 * the lengths are those of `note.schemas.ts`.
 *
 * - A link row that is not empty must hold a web link ([isLink]).
 * - A text or one link is required. This error is on the text field, and it shows only when no
 *   link row has an error of its own: a wrong row already tells the user what to fix.
 *
 * An empty link row is not an error. The server drops it at Save. A title is not required.
 */
fun validateNoteDraft(draft: NoteDraft): Map<NoteField, FieldMessage> {
    val errors = mutableMapOf<NoteField, FieldMessage>()

    tooLong(draft.title, NOTE_TITLE_LIMIT)?.let { errors[NoteField.Title] = it }
    tooLong(draft.text, NOTE_TEXT_LIMIT)?.let { errors[NoteField.Text] = it }

    draft.links.forEachIndexed { index, link ->
        when {
            link.isBlank() -> Unit
            link.length > NOTE_LINK_LIMIT -> errors[NoteField.Link(index)] = FieldMessage.TooLong(NOTE_LINK_LIMIT)
            !isLink(link.trim()) -> errors[NoteField.Link(index)] = FieldMessage.Key.NotALink
        }
    }

    val noRowFailed = errors.keys.none { it is NoteField.Link }
    if (noRowFailed && draft.text.isNullOrBlank() && draft.links.all { it.isBlank() }) {
        errors[NoteField.Text] = FieldMessage.Key.TextOrLinkRequired
    }

    return errors
}

internal const val NOTE_TITLE_LIMIT = 200
internal const val NOTE_TEXT_LIMIT = 4_000

private fun tooLong(value: String?, limit: Int): FieldMessage? =
    if (value != null && value.length > limit) FieldMessage.TooLong(limit) else null
