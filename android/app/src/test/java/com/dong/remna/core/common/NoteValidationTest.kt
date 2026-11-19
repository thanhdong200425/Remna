package com.dong.remna.core.common

import com.dong.remna.core.domain.note.NoteDraft
import com.dong.remna.core.domain.note.NoteField
import org.junit.Assert.assertEquals
import org.junit.Test

/** The same rules as `note-draft.service.ts` on the server. */
class NoteValidationTest {

    @Test
    fun `a note with only a text is valid, also with no title`() {
        assertEquals(emptyMap<NoteField, FieldMessage>(), validateNoteDraft(NoteDraft(text = "Wi-Fi: lumen2026")))
    }

    @Test
    fun `a note with only a link is valid`() {
        assertEquals(
            emptyMap<NoteField, FieldMessage>(),
            validateNoteDraft(NoteDraft(title = "Oats", links = listOf("example.com/overnight-oats"))),
        )
    }

    @Test
    fun `a note with no text and no link is told to add one`() {
        assertEquals(
            mapOf(NoteField.Text to FieldMessage.Key.TextOrLinkRequired),
            validateNoteDraft(NoteDraft(title = "Oats")),
        )
    }

    /** The server trims before it checks, so spaces are no text and an empty row is no link. */
    @Test
    fun `a blank text and an empty link row do not count`() {
        assertEquals(
            mapOf(NoteField.Text to FieldMessage.Key.TextOrLinkRequired),
            validateNoteDraft(NoteDraft(text = "  ", links = listOf("", " "))),
        )
    }

    /** The screen shows one empty row when the note has no link. It is dropped at Save. */
    @Test
    fun `an empty link row is no error when the note has a text`() {
        assertEquals(
            emptyMap<NoteField, FieldMessage>(),
            validateNoteDraft(NoteDraft(text = "½ cup oats", links = listOf(""))),
        )
    }

    @Test
    fun `a row that is not a web link is named by its place`() {
        assertEquals(
            mapOf(NoteField.Link(1) to FieldMessage.Key.NotALink),
            validateNoteDraft(NoteDraft(text = "a", links = listOf("example.com/a", "javascript:alert(1)"))),
        )
    }

    /** A wrong row already tells the user what to fix. */
    @Test
    fun `a wrong row is the only error of a note with no text`() {
        assertEquals(
            mapOf(NoteField.Link(0) to FieldMessage.Key.NotALink),
            validateNoteDraft(NoteDraft(links = listOf("see the page"))),
        )
    }

    @Test
    fun `a link with spaces around it is checked without them`() {
        assertEquals(
            emptyMap<NoteField, FieldMessage>(),
            validateNoteDraft(NoteDraft(links = listOf(" example.com/a "))),
        )
    }

    @Test
    fun `a value over the limit of the server is refused`() {
        val errors = validateNoteDraft(
            NoteDraft(
                title = "t".repeat(201),
                text = "a".repeat(4_001),
                links = listOf("example.com/" + "a".repeat(2_000)),
            ),
        )

        assertEquals(
            mapOf(
                NoteField.Title to FieldMessage.TooLong(200),
                NoteField.Text to FieldMessage.TooLong(4000),
                NoteField.Link(0) to FieldMessage.TooLong(2000),
            ),
            errors,
        )
    }

    @Test
    fun `a value at the limit is accepted`() {
        assertEquals(
            emptyMap<NoteField, FieldMessage>(),
            validateNoteDraft(NoteDraft(title = "t".repeat(200), text = "a".repeat(4_000))),
        )
    }
}
