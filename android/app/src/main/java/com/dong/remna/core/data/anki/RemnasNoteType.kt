package com.dong.remna.core.data.anki

import com.dong.remna.core.domain.library.SavedItem
import java.security.MessageDigest

/*
 * The "Remnas" note type, and the pure rules around it. No Android class is used here, so the JVM
 * tests cover every line. `ContentProviderAnkiDroid` does the provider calls.
 */

/** The package of AnkiDroid. Its provider and its permission must both belong to this package. */
internal const val ANKI_DROID_PACKAGE = "com.ichi2.anki"

/**
 * The SHA-256 of the certificates AnkiDroid is signed with, in lower case.
 *
 * A package name is only text: a fake app can use the name of AnkiDroid when AnkiDroid is not
 * installed. A signature cannot be copied, so this is what shows that the app is AnkiDroid.
 * - The first one is AnkiDroid's own key, for Google Play and the releases on GitHub. The AnkiDroid
 *   README publishes it, and the Google Play build on the test device has it (checked 2026-10-11).
 * - The second one is F-Droid's key for this app. F-Droid builds AnkiDroid itself and signs it.
 *   Taken from F-Droid's own verification report (verification.f-droid.org).
 *
 * A build with another key, for example one a developer made from the source, counts as "not
 * installed". Add its certificate here to accept it.
 */
internal val ANKI_DROID_SIGNERS = setOf(
    "2071534f0f4b5e54ae952dd275d70da6e3459ee69909d2ab1b4843c4c5b21a45",
    "24a3d4756c62dd69c86df69aa7fa327b2a6bf55f55c4a1749f99bd1da75906bb",
)

/** For a list of signers read from the package: there must be one, and every one must be known. */
internal fun areKnownAnkiDroidSigners(sha256Digests: Collection<String>): Boolean =
    sha256Digests.isNotEmpty() && sha256Digests.all { it.lowercase() in ANKI_DROID_SIGNERS }

internal fun sha256Hex(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

internal fun String.hexToBytes(): ByteArray = chunked(2).map { it.toInt(16).toByte() }.toByteArray()

/**
 * True when the app behind the AnkiDroid authority is AnkiDroid.
 *
 * An authority, a permission name and a package name are only text. While AnkiDroid is not
 * installed, another app can declare all three: the provider, to receive what Remnas sends, and the
 * permission with the level "normal", so Android gives it to Remnas with no dialog. The words come
 * from the user's screenshots, so Remnas sends them only when all of this is true:
 * - the provider is in the AnkiDroid package;
 * - the permission is defined by that package, and the user must still allow it in a dialog;
 * - the package is signed with a key of AnkiDroid ([ANKI_DROID_SIGNERS]).
 */
internal fun isAnkiDroid(
    providerPackage: String?,
    permissionOwner: String?,
    permissionAsksTheUser: Boolean,
    signedByAKnownKey: Boolean,
): Boolean = providerPackage == ANKI_DROID_PACKAGE &&
    permissionOwner == ANKI_DROID_PACKAGE &&
    permissionAsksTheUser &&
    signedByAKnownKey

internal const val NOTE_TYPE_NAME = "Remnas"

/** The user chose this layout on 2026-10-11: one field per value, so they can change the card in Anki. */
internal val NOTE_TYPE_FIELDS = listOf("Word", "Definition", "Pronunciation", "Part of speech", "Example", "Sentence")

internal const val CARD_NAME = "Card 1"

/** Every note gets this tag, so the user can find all Remnas cards in Anki. */
internal const val NOTE_TAG = "remnas"

internal const val FRONT = """<div class="word">{{Word}}</div>"""

/**
 * The dot between pronunciation and part of speech shows only when both exist. The sentence shows
 * only when there is no example: the two are often the same text.
 */
internal const val BACK = """<div class="word">{{Word}}</div>
<div class="info">{{Pronunciation}}{{#Pronunciation}}{{#Part of speech}} · {{/Part of speech}}{{/Pronunciation}}{{Part of speech}}</div>
<hr id="answer">
<div class="definition">{{Definition}}</div>
{{#Example}}<div class="example">{{Example}}</div>{{/Example}}
{{^Example}}{{#Sentence}}<div class="example">{{Sentence}}</div>{{/Sentence}}{{/Example}}"""

/** Sizes and spacing only, and no colors. Anki's night mode then still works. */
internal const val CARD_CSS = """.card { font-family: arial; font-size: 20px; text-align: center; }
.word { font-size: 32px; font-weight: bold; }
.info { font-size: 16px; opacity: 0.7; margin-top: 4px; }
.definition { margin-top: 8px; }
.example { font-style: italic; opacity: 0.8; margin-top: 12px; }"""

/** Anki joins the fields of a note, and the field names of a note type, with this character. */
internal const val FIELD_SEPARATOR = '\u001f'

/** One note type as AnkiDroid lists it. [fields] is in the order Anki stores the values. */
internal data class NoteTypeInfo(val id: Long, val name: String, val fields: List<String>)

/**
 * The note type to use, or null for "create one".
 *
 * The remembered id comes first, so a note type the user renamed still works. A note type must
 * still have all six fields: Remnas never changes a note type, and it cannot fill a field that is
 * gone. More fields are fine. They stay empty.
 */
internal fun pickNoteType(rememberedId: Long?, noteTypes: List<NoteTypeInfo>): NoteTypeInfo? {
    val usable = noteTypes.filter { it.fields.containsAll(NOTE_TYPE_FIELDS) }
    return usable.firstOrNull { it.id == rememberedId } ?: usable.firstOrNull { it.name == NOTE_TYPE_NAME }
}

/**
 * The values of one note, in the order of [fieldNames].
 *
 * They go in by field name and not by position, because the user can move or add fields in Anki.
 * AnkiDroid rejects a note whose number of values differs from the number of fields.
 */
internal fun ankiFieldValues(word: SavedItem.Word, fieldNames: List<String>): List<String> {
    val byName = mapOf(
        "Word" to word.term,
        "Definition" to word.definition,
        "Pronunciation" to word.pronunciation,
        "Part of speech" to word.partOfSpeech,
        "Example" to word.example,
        "Sentence" to word.sourceSentence,
    )
    return fieldNames.map { name -> ankiHtml(byName[name].orEmpty()) }
}

/**
 * The text of a field as a person reads it on the card.
 *
 * The backslash becomes its full-width form. Anki runs MathJax on a card, and MathJax reads the
 * text the card shows, so an entity would not stop it: `\(`, `\[` and `\begin{…}` all need a real
 * backslash. With no backslash in the text, none of them can be written.
 * The field separator cannot be part of a value.
 */
internal fun ankiText(text: String): String = text
    .trim()
    .replace(FIELD_SEPARATOR.toString(), " ")
    .replace('\\', '\uFF3C')

/**
 * An Anki field is HTML with some markup of Anki on top. The text of a word comes from a screenshot,
 * which can show text another person wrote, so every character with a meaning is written as text:
 * - `& < >`: or a `<` in a definition would cut the card, and a `<script>` would run in it.
 * - The square brackets: Anki reads the sound tag as a file to play and the latex tag as LaTeX to
 *   run.
 * - The braces: the signs of a card template and of a cloze.
 *
 * Each one becomes an HTML entity. A card shows the same text as [ankiText].
 */
internal fun ankiHtml(text: String): String = ankiText(text)
    .replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
    .replace("[", "&#91;")
    .replace("]", "&#93;")
    .replace("{", "&#123;")
    .replace("}", "&#125;")
    .replace("\r\n", "<br>")
    .replace("\n", "<br>")
    .replace("\r", "<br>")

/**
 * The number Anki stores in the `csum` column of a note: the first 8 hex digits of the SHA-1 of the
 * first field, as text with no HTML. Remnas uses it to find the note of a word.
 */
internal fun ankiChecksum(plainFirstField: String): Long {
    val digest = MessageDigest.getInstance("SHA-1").digest(plainFirstField.trim().toByteArray(Charsets.UTF_8))
    return digest.take(4).fold(0L) { number, byte -> (number shl 8) or (byte.toLong() and 0xff) }
}
