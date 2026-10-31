package com.dong.remna.core.common

import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.domain.vocabulary.isValidCustomWordSeparator
import java.text.Normalizer

/**
 * The largest export Remnas copies or shares.
 *
 * The clipboard and a share both travel through Binder, which has about 1 MB for everything the app
 * sends at one moment. A character is two bytes there, so this is about 200 KB: far below the limit,
 * and about 1,000 words. A larger library needs a file export, which does not exist yet.
 */
const val MAX_EXPORT_CHARS = 100_000

/**
 * Saved words as text for another app: one line per word, with the word, a tab, then the
 * definition.
 *
 * This is the form the Quizlet import reads ("tab" between term and definition, "new line" between
 * cards). Anki's text import and every spreadsheet read it too. A tab or a line break inside a
 * value would split a card in two, so each one becomes a space.
 *
 * The text of a word comes from a screenshot, which can show text another person wrote. Each
 * program that reads the export gives some characters a meaning, so the export takes that meaning
 * away:
 *
 * - **No cell starts a formula.** A spreadsheet runs a cell that starts with `=`, `+`, `-` or `@`
 *   as a formula, and a formula can send the sheet's data to another server. A `'` goes in front of
 *   such a character, the sign spreadsheets read as "this is text". The cost: a word like "-ness"
 *   shows as "'-ness" in Quizlet. See [withNoFormulaStart] for where a cell can start.
 * - **No line starts with `#`.** Anki reads such a line as a note about the file. `#html:true` in
 *   the first line would make Anki read every field as HTML. A word that starts with `#` gets the
 *   `'` too.
 * - **No HTML, no Anki tag and no MathJax.** Anki can read an imported field as HTML and run a
 *   script in it. It gives `[sound:…]` and `[latex]` a meaning, and it runs MathJax on the text
 *   between `\(` and `\)`. See [withNoMarkup].
 *
 * The order is the order of [words]. The library gives them newest first.
 */
fun wordsAsTabSeparatedText(words: List<SavedItem.Word>): String = wordsAsSeparatedText(words, "\t")

/** Keep the existing cell sanitization; only the separator between fields changes. */
fun wordsAsSeparatedText(words: List<SavedItem.Word>, separator: String): String {
    require(separator == "\t" || isValidCustomWordSeparator(separator))
    return words.joinToString(separator = "\n") { word ->
        "${word.term.asCell(startsTheLine = true)}$separator${word.definition.asCell(startsTheLine = false)}"
    }
}

private fun String.asCell(startsTheLine: Boolean): String =
    replace(BREAKS, " ").trim().withNoMarkup().withNoFormulaStart(startsTheLine)

/**
 * Takes the meaning out of the characters Anki reads as markup.
 *
 * The export is plain text, so it cannot use `&lt;`: Quizlet and a spreadsheet would show those
 * characters. A full-width form looks the same to a person and has no meaning for any program:
 * - `<` and `>`: Anki can read an imported field as HTML and run a script in it.
 * - The backslash: it starts MathJax, which Anki runs on a card. `\(`, `\[` and `\begin{…}` all
 *   need it, and so does every MathJax command, such as the one that makes a link. So every
 *   backslash changes, and none of them can be written.
 * - The `&` of an HTML entity: `&#92;` is a backslash again once Anki reads the field as HTML.
 *   "R&D" and "salt & pepper" are no entities and stay as they are.
 * - The opening bracket of an Anki tag such as the sound tag. Other brackets stay, so
 *   "(informal) good" and a list number in brackets are not changed.
 */
private fun String.withNoMarkup(): String = replace('<', '\uFF1C')
    .replace('>', '\uFF1E')
    .replace('\\', '\uFF3C')
    .replace(ENTITY_START, "\uFF06")
    .replace(ANKI_TAG_START, "\uFF3B")

/**
 * Puts a `'` in front of every character that could start a formula.
 *
 * Where a cell starts is decided by the program that reads the text, not by this file. The check
 * must read the text the way the most forgiving reader does, or a value passes here and still runs
 * there. So four things are counted in:
 * - **A cell can start after a comma or a semicolon.** A user can save the text as a `.csv` file.
 *   A spreadsheet then splits each line at commas or semicolons and not at the tab, and
 *   `nice,=1+1` gives a cell that holds `=1+1`.
 * - **Characters a reader can drop before a cell**: spaces, control characters, invisible ones such
 *   as the zero-width space or the byte order mark, and a `'`. The first character after them
 *   decides.
 * - **Other forms of the same sign**, such as the full-width `＝` of East Asian keyboards. Each
 *   character is compared in its plain form.
 * - **A quote at the start of a cell.** `"=1+1"` is a quoted field, and the reader removes the
 *   quotes first. A quoted field can also take in the cells after it. So no cell starts with a
 *   quote.
 *
 * The text is read by code point and not by `Char`: an invisible character outside the first 65,536
 * is two `Char` values, and neither of them looks invisible alone.
 *
 * @param startsTheLine the value is the first one of its line, where a `#` has a meaning for Anki.
 */
private fun String.withNoFormulaStart(startsTheLine: Boolean): String {
    val safe = StringBuilder(length + 2)
    var atCellStart = true
    var atLineStart = startsTheLine
    var index = 0
    while (index < length) {
        val codePoint = codePointAt(index)
        val text = substring(index, index + Character.charCount(codePoint))
        val plain = Normalizer.normalize(text, Normalizer.Form.NFKC).firstOrNull()
        when {
            plain in CELL_SEPARATORS -> {
                atCellStart = true
                atLineStart = false
            }

            atCellStart && canBeDroppedBeforeACell(codePoint) -> Unit

            atCellStart && (plain == '"' || plain in FORMULA_STARTS || (atLineStart && plain == '#')) -> {
                safe.append('\'')
                atCellStart = false
                atLineStart = false
            }

            else -> {
                atCellStart = false
                atLineStart = false
            }
        }
        safe.append(text)
        index += text.length
    }
    return safe.toString()
}

private fun canBeDroppedBeforeACell(codePoint: Int): Boolean = Character.isWhitespace(codePoint) ||
    Character.isSpaceChar(codePoint) ||
    Character.isISOControl(codePoint) ||
    Character.getType(codePoint) == Character.FORMAT.toInt() ||
    codePoint == '\''.code ||
    INVISIBLE_RANGES.any { codePoint in it }

/**
 * Invisible characters that Unicode does not put in the "format" group: the combining grapheme
 * joiner, the Hangul fillers, the Khmer inherent vowels, the Mongolian variation selectors and the
 * two blocks of variation selectors.
 */
private val INVISIBLE_RANGES = listOf(
    0x034F..0x034F,
    0x115F..0x1160,
    0x17B4..0x17B5,
    0x180B..0x180F,
    0x3164..0x3164,
    0xFE00..0xFE0F,
    0xFFA0..0xFFA0,
    0xE0100..0xE01EF,
)

/**
 * Everything a program can read as "a new line" or "a new cell": every control character (tab,
 * line feed, carriage return, vertical tab, form feed, next line) and the two Unicode separators.
 */
private val BREAKS = Regex("[\\p{Cc}\\u2028\\u2029]+")

private val FORMULA_STARTS = setOf('=', '+', '-', '@')

/** The signs a `.csv` file uses between cells, next to the tab this export writes itself. */
private val CELL_SEPARATORS = setOf(',', ';')

/**
 * The `&` of an HTML entity: a named one, which ends with a `;`, or a numbered one. A browser reads
 * a numbered entity with no `;` at its end too, so a `&` right before a `#` always counts.
 */
private val ENTITY_START = Regex("&(?=#|[0-9A-Za-z]+;)")

/**
 * The opening bracket of the tags Anki reads in a field: sound, anki, latex, and the two LaTeX tags
 * written with one or two dollar signs. The closing form with a slash counts too.
 */
private val ANKI_TAG_START = Regex("\\[(?=/?(?:sound:|anki:|latex]|\\u0024\\u0024?]))", RegexOption.IGNORE_CASE)
