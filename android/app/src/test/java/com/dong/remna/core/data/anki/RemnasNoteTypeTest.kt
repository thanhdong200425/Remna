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

    /**
     * Anki plays a sound tag as a file, runs a latex tag as LaTeX, and reads braces as a template
     * or a cloze. As entities they are only text, and the card shows the same characters.
     */
    @Test
    fun `the markup of Anki is written as entities`() {
        assertEquals("&#91;sound:x.mp3&#93;", ankiHtml("[sound:x.mp3]"))
        assertEquals("&#91;latex&#93;\uFF3Cinput&#123;a&#125;&#91;/latex&#93;", ankiHtml("[latex]\\input{a}[/latex]"))
        assertEquals(
            "&#123;&#123;c1::word&#125;&#125; &#123;&#123;FrontSide&#125;&#125;",
            ankiHtml("{{c1::word}} {{FrontSide}}"),
        )
        // The "&" of an entity this function wrote is not escaped a second time.
        assertEquals("&lt;&#91;&amp;&#93;&gt;", ankiHtml("<[&]>"))
    }

    /**
     * Anki runs MathJax on a card, and MathJax reads the text the card shows. An entity for the
     * backslash would be a backslash again there, so the character itself changes.
     */
    @Test
    fun `a backslash becomes its full-width form, so no MathJax can start`() {
        val html = ankiHtml("\\(\\href{javascript:alert(1)}{tap}\\) \\[x\\] \\begin{equation}")

        assertEquals(
            "\uFF3C(\uFF3Chref&#123;javascript:alert(1)&#125;&#123;tap&#125;\uFF3C) " +
                "\uFF3C&#91;x\uFF3C&#93; \uFF3Cbegin&#123;equation&#125;",
            html,
        )
        assertFalse(html.contains('\\'))
    }

    /** The "&" is written as text, so the card shows these five characters and no backslash. */
    @Test
    fun `an entity in the text cannot bring a backslash back`() {
        assertEquals("&amp;#92;(x&amp;#92;) &amp;bsol;(y", ankiHtml("&#92;(x&#92;) &bsol;(y"))
    }

    /**
     * Anki makes its checksum from the text the card shows. `ankiText` is that text, so the search
     * for the note of a word must use it and not the word as Remnas stores it.
     */
    @Test
    fun `the text of a field is the word as the card shows it`() {
        assertEquals("C:\uFF3CUsers", ankiText("  C:\\Users "))
        assertEquals("a b", ankiText("a${FIELD_SEPARATOR}b"))
        assertEquals("R&D <b> [x]", ankiText("R&D <b> [x]"))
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

    private fun trusted(
        providerPackage: String? = ANKI_DROID_PACKAGE,
        permissionOwner: String? = ANKI_DROID_PACKAGE,
        permissionAsksTheUser: Boolean = true,
        signedByAKnownKey: Boolean = true,
    ) = isAnkiDroid(providerPackage, permissionOwner, permissionAsksTheUser, signedByAKnownKey)

    @Test
    fun `the AnkiDroid package with its own permission and a known key is AnkiDroid`() {
        assertTrue(trusted())
    }

    /** Without AnkiDroid on the phone, any app can declare the authority and get what Remnas sends. */
    @Test
    fun `another app that took the authority is not AnkiDroid`() {
        assertFalse(trusted(providerPackage = "com.evil.cards", permissionOwner = "com.evil.cards"))
        assertFalse(trusted(providerPackage = "com.evil.cards"))
        assertFalse(trusted(providerPackage = null, permissionOwner = null))
    }

    /** The same app can declare the permission with the level "normal". Android then asks nobody. */
    @Test
    fun `a permission that another app defined, or that asks nobody, is not trusted`() {
        assertFalse(trusted(permissionOwner = "com.evil.cards"))
        assertFalse(trusted(permissionAsksTheUser = false))
        assertFalse(trusted(permissionOwner = null, permissionAsksTheUser = false))
    }

    /** A fake app can use the package name of AnkiDroid. It cannot have AnkiDroid's signature. */
    @Test
    fun `the right package name with an unknown key is not AnkiDroid`() {
        assertFalse(trusted(signedByAKnownKey = false))
    }

    @Test
    fun `the keys of Google Play and of F-Droid are known`() {
        // The value the AnkiDroid README publishes, and the one of F-Droid's own build.
        assertTrue(areKnownAnkiDroidSigners(listOf("2071534f0f4b5e54ae952dd275d70da6e3459ee69909d2ab1b4843c4c5b21a45")))
        assertTrue(areKnownAnkiDroidSigners(listOf("24a3d4756c62dd69c86df69aa7fa327b2a6bf55f55c4a1749f99bd1da75906bb")))
        // Tools print the same value in upper case.
        assertTrue(areKnownAnkiDroidSigners(listOf("2071534F0F4B5E54AE952DD275D70DA6E3459EE69909D2AB1B4843C4C5B21A45")))
    }

    /** Some old Android versions list a second certificate next to the real one. One unknown is enough. */
    @Test
    fun `an unknown signer next to a known one is not trusted, and no signer is not trusted`() {
        val known = ANKI_DROID_SIGNERS.first()
        val unknown = sha256Hex("another key".toByteArray())

        assertFalse(areKnownAnkiDroidSigners(listOf(known, unknown)))
        assertFalse(areKnownAnkiDroidSigners(listOf(unknown)))
        assertFalse(areKnownAnkiDroidSigners(emptyList()))
    }

    @Test
    fun `a digest is 64 hex characters and turns back into its 32 bytes`() {
        // The SHA-256 of the empty input, a value every reference lists.
        val empty = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"

        assertEquals(empty, sha256Hex(ByteArray(0)))
        assertEquals(32, empty.hexToBytes().size)
        assertEquals(empty, empty.hexToBytes().joinToString("") { "%02x".format(it) })
    }

    // --- the card ---------------------------------------------------------------------------------

    /** A template that names a field the note type does not have shows an error on every card. */
    @Test
    fun `the card templates use only the six fields`() {
        val used = Regex("""\{\{[#^/]?([^}]+)\}\}""").findAll(FRONT + BACK).map { it.groupValues[1] }.toSet()

        assertEquals(NOTE_TYPE_FIELDS.toSet(), used)
    }
}
