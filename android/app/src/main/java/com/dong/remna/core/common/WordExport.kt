package com.dong.remna.core.common

import com.dong.remna.core.domain.library.SavedItem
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
 * **No cell starts a formula.** A spreadsheet runs a cell that starts with `=`, `+`, `-` or `@` as
 * a formula, and a formula can send the sheet's data to another server. The text of a word comes
 * from a screenshot, which can show text another person wrote. So a `'` goes in front of such a
 * character, the sign spreadsheets read as "this is text". The cost: a word like "-ness" shows as
 * "'-ness" in Quizlet. See [withNoFormulaStart] for where a cell can start.
 *
 * **No line starts with `#`.** Anki reads such a line as a note about the file. `#html:true` in the
 * first line would make Anki read every field as HTML. So a word that starts with `#` gets the `'`
 * too.
 *
 * The order is the order of [words]. The library gives them newest first.
 */
fun wordsAsTabSeparatedText(words: List<SavedItem.Word>): String = words.joinToString(separator = "\n") { word ->
    "${word.term.asCell(startsTheLine = true)}\t${word.definition.asCell()}"
}

private fun String.asCell(startsTheLine: Boolean = false): String {
    val safe = replace(BREAKS, " ").trim().withNoFormulaStart()
    return if (startsTheLine && safe.startsWith('#')) "'$safe" else safe
}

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
 *   as the zero-width space, and a `'`. The first character after them decides.
 * - **The full-width signs** of East Asian keyboards. A spreadsheet in those languages reads `＝` as
 *   `=`, so each character is compared in its plain form.
 * - **A quote at the start of a cell.** `"=1+1"` is a quoted field, and the reader removes the
 *   quotes first. A quoted field can also take in the cells after it. So no cell starts with a
 *   quote.
 */
private fun String.withNoFormulaStart(): String {
    val safe = StringBuilder(length + 2)
    var atCellStart = true
    for (char in this) {
        val plain = Normalizer.normalize(char.toString(), Normalizer.Form.NFKC).singleOrNull() ?: char
        when {
            plain in CELL_SEPARATORS -> atCellStart = true

            atCellStart && char.canBeDroppedBeforeACell() -> Unit

            atCellStart && (char == '"' || plain in FORMULA_STARTS) -> {
                safe.append('\'')
                atCellStart = false
            }

            else -> atCellStart = false
        }
        safe.append(char)
    }
    return safe.toString()
}

private fun Char.canBeDroppedBeforeACell(): Boolean =
    isWhitespace() || isISOControl() || category == CharCategory.FORMAT || this == '\''

/**
 * Everything a program can read as "a new line" or "a new cell": every control character (tab,
 * line feed, carriage return, vertical tab, form feed, next line) and the two Unicode separators.
 */
private val BREAKS = Regex("[\\p{Cc}\\u2028\\u2029]+")

private val FORMULA_STARTS = setOf('=', '+', '-', '@')

/** The signs a `.csv` file uses between cells, next to the tab this export writes itself. */
private val CELL_SEPARATORS = setOf(',', ';')
