package com.dong.remna.core.data.analysis

import com.dong.remna.core.domain.note.NoteDraft
import kotlinx.serialization.Serializable

/**
 * The finalize body of a note. `note.schemas.ts` is the contract.
 *
 * **No default values**, for the reason written out in [ReservationDraftDto]: a missing key is a
 * 422, also for a list with nothing in it.
 *
 * The draft of a note needs no DTO. Its wire shape, `{ title, text, links }`, is the shape of
 * [NoteDraft], which is decoded directly.
 */
@Serializable
data class NoteBodyDto(val title: String?, val text: String?, val links: List<String>)

/**
 * The values as the user typed them, with the link rows in the order of the screen. An emptied
 * row is sent too: the server drops it, and it names a wrong row by its place in this list
 * (`links.1`), which is then the row of the screen. The server adds `https://` to a link with no
 * scheme.
 */
fun NoteDraft.toBody(): NoteBodyDto = NoteBodyDto(title = title, text = text, links = links)
