@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.data.anki

import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.testing.SavedItemFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.ExperimentalTime

class RemnasNoteTypeTest {

    private val word: SavedItem.Word = SavedItemFixtures.word(
        "w1",
        term = "ephemeral",
        definition = "Lasting for a very short time.",
        partOfSpeech = "adjective",
        example = "Fame is ephemeral.",
        sourceSentence = "Fame is ephemeral, they say.",
    ).copy(pronunciation = "/ɪˈfem.ər.əl/")

    // --- field values ----------------------------------------------------------------------------

    @Test
    fun `values follow the six fields of a new note type`() {
        assertEquals(
            listOf(
                "ephemeral",
                "Lasting for a very short time.",
                "/ɪˈfem.ər.əl/",
                "adjective",
                "Fame is ephemeral.",
                "Fame is ephemeral, they say.",
            ),
            ankiFieldValues(word, NOTE_TYPE_FIELDS),
        )
    }

    /** The user moved fields in Anki. The values go in by name, so each one is still in its field. */
    @Test
    fun `values follow the field order of the note type`() {
        val moved = listOf("Definition", "Word", "Sentence", "Example", "Part of speech", "Pronunciation")

        assertEquals(
            listOf(
                "Lasting for a very short time.",
                "ephemeral",
                "Fame is ephemeral, they say.",
                "Fame is ephemeral.",
                "adjective",
                "/ɪˈfem.ər.əl/",
            ),
            ankiFieldValues(word, moved),
        )
    }

    /** AnkiDroid rejects a note with fewer values than fields, so a field Remnas does not know gets "". */
    @Test
    fun `an extra field is left empty`() {
        val values = ankiFieldValues(word, NOTE_TYPE_FIELDS + "My notes")

        assertEquals(7, values.size)
        assertEquals("", values.last())
    }

    @Test
    fun `a value the word does not have is empty, not the text null`() {
        val bare = SavedItemFixtures.word("w2", term = "terse", partOfSpeech = null)

        assertEquals(
            listOf("terse", "Present everywhere at once.", "", "", "", ""),
            ankiFieldValues(bare, NOTE_TYPE_FIELDS),
        )
    }

    /** An Anki field is HTML. Without this, "a < b" would cut the card at the "<". */
    @Test
    fun `html characters are escaped`() {
        assertEquals("R&amp;D costs &lt; 5 &gt; 3", ankiHtml("R&D costs < 5 > 3"))
        // The "&" of an escape that this function wrote must not be escaped a second time.
        assertEquals("&lt;b&gt;", ankiHtml("<b>"))
    }

    @Test
    fun `a line break becomes a br tag, and the field separator a space`() {
        assertEquals("one<br>two<br>three", ankiHtml("one\ntwo\r\nthree"))
        assertEquals("a b", ankiHtml("a${FIELD_SEPARATOR}b"))
        assertEquals("padded", ankiHtml("  padded  "))
    }

    // --- checksum --------------------------------------------------------------------------------

    /**
     * Anki's own rule: the first 8 hex digits of the SHA-1 of the first field. The SHA-1 of "hello"
     * is aaf4c61d dcc5e8a2 ..., a value every SHA-1 reference lists.
     */
    @Test
    fun `the checksum is the first eight hex digits of the SHA-1`() {
        assertEquals(0xaaf4c61dL, ankiChecksum("hello"))
        // da39a3ee is the SHA-1 of the empty text.
        assertEquals(0xda39a3eeL, ankiChecksum(""))
    }

    /** The same word must give the same number, or Remnas would not find its own note again. */
    @Test
    fun `the checksum ignores spaces around the word`() {
        assertEquals(ankiChecksum("hello"), ankiChecksum("  hello "))
    }

    // --- which note type -------------------------------------------------------------------------

    private fun noteType(id: Long, name: String = NOTE_TYPE_NAME, fields: List<String> = NOTE_TYPE_FIELDS) =
        NoteTypeInfo(id = id, name = name, fields = fields)

    /** The user renamed the note type in Anki. The remembered id still finds it. */
    @Test
    fun `the remembered note type is used while it has all six fields`() {
        val renamed = noteType(7, name = "My vocabulary")
        val other = noteType(9)

        assertEquals(renamed, pickNoteType(rememberedId = 7, noteTypes = listOf(other, renamed)))
    }

    /** Anki was installed again, so the remembered id means nothing. */
    @Test
    fun `a note type named Remnas is used when the remembered one is gone`() {
        val basic = noteType(1, name = "Basic", fields = listOf("Front", "Back"))
        val remnas = noteType(9)

        assertEquals(remnas, pickNoteType(rememberedId = 7, noteTypes = listOf(basic, remnas)))
        assertEquals(remnas, pickNoteType(rememberedId = null, noteTypes = listOf(basic, remnas)))
    }

    /** Remnas never changes a note type, and it cannot fill a field the user removed. */
    @Test
    fun `a note type that lost a field is not used`() {
        val cut = noteType(7, fields = NOTE_TYPE_FIELDS - "Sentence")

        assertNull(pickNoteType(rememberedId = 7, noteTypes = listOf(cut)))
    }

    @Test
    fun `a note type with more fields is used`() {
        val more = noteType(7, fields = NOTE_TYPE_FIELDS + "My notes")

        assertEquals(more, pickNoteType(rememberedId = null, noteTypes = listOf(more)))
    }

    @Test
    fun `no match means create one`() {
        val basic = noteType(1, name = "Basic", fields = listOf("Front", "Back"))

        assertNull(pickNoteType(rememberedId = null, noteTypes = listOf(basic)))
        assertNull(pickNoteType(rememberedId = 7, noteTypes = emptyList()))
    }

    // --- is it AnkiDroid? ------------------------------------------------------------------------

    @Test
    fun `the AnkiDroid package with its own permission that asks the user is AnkiDroid`() {
        assertTrue(isAnkiDroid("com.ichi2.anki", permissionOwner = "com.ichi2.anki", permissionAsksTheUser = true))
    }

    /** Without AnkiDroid on the phone, any app can declare the authority and get what Remnas sends. */
    @Test
    fun `another app that took the authority is not AnkiDroid`() {
        assertFalse(isAnkiDroid("com.evil.cards", permissionOwner = "com.evil.cards", permissionAsksTheUser = true))
        assertFalse(isAnkiDroid("com.evil.cards", permissionOwner = "com.ichi2.anki", permissionAsksTheUser = true))
    }

    /** The same app can declare the permission with the level "normal". Android then asks nobody. */
    @Test
    fun `a permission that another app defined, or that asks nobody, is not trusted`() {
        assertFalse(isAnkiDroid("com.ichi2.anki", permissionOwner = "com.evil.cards", permissionAsksTheUser = true))
        assertFalse(isAnkiDroid("com.ichi2.anki", permissionOwner = "com.ichi2.anki", permissionAsksTheUser = false))
        assertFalse(isAnkiDroid("com.ichi2.anki", permissionOwner = null, permissionAsksTheUser = false))
        assertFalse(isAnkiDroid(null, permissionOwner = null, permissionAsksTheUser = false))
    }

    // --- the card ---------------------------------------------------------------------------------

    /** A template that names a field the note type does not have shows an error on every card. */
    @Test
    fun `the card templates use only the six fields`() {
        val used = Regex("""\{\{[#^/]?([^}]+)\}\}""").findAll(FRONT + BACK).map { it.groupValues[1] }.toSet()

        assertEquals(NOTE_TYPE_FIELDS.toSet(), used)
    }
}
