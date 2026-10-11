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
 * **A value never starts a formula.** A spreadsheet runs a pasted cell that starts with `=`, `+`,
 * `-` or `@` as a formula, and a formula can send the sheet's data to another server. The text of a
 * word comes from a screenshot, which can show text another person wrote. So such a value gets a
 * `'` in front, the sign spreadsheets read as "this is text". The cost: a word like "-ness" shows
 * as "'-ness" in Quizlet. See [couldStartAFormula] for what counts as "starts with".
 *
 * The order is the order of [words]. The library gives them newest first.
 */
fun wordsAsTabSeparatedText(words: List<SavedItem.Word>): String =
    words.joinToString(separator = "\n") { word -> "${word.term.asCell()}\t${word.definition.asCell()}" }

private fun String.asCell(): String {
    val oneLine = replace(BREAKS, " ").trim()
    return if (oneLine.couldStartAFormula()) "'$oneLine" else oneLine
}

/**
 * True when some spreadsheet could read this value as a formula.
 *
 * The check must read a value the way the most forgiving spreadsheet does. If it is stricter, a
 * value passes here and still runs there. So three things are counted in:
 * - Characters a program can drop before it reads a cell: spaces, control characters, and invisible
 *   ones such as the zero-width space. The first character after them decides.
 * - The full-width signs of East Asian keyboards. A spreadsheet in those languages reads `＝` as
 *   `=`, so the character is compared in its plain form.
 * - A quote at the start. `"=1+1"` is a quoted field, and the program removes the quotes first. A
 *   value that starts with a quote always gets the `'`, so a cell never opens a quoted field that
 *   could take in the cells after it.
 */
private fun String.couldStartAFormula(): Boolean {
    val first = firstOrNull { !it.canBeDroppedBeforeACell() } ?: return false
    if (first == '"') return true
    return Normalizer.normalize(first.toString(), Normalizer.Form.NFKC).firstOrNull() in FORMULA_STARTS
}

private fun Char.canBeDroppedBeforeACell(): Boolean =
    isWhitespace() || isISOControl() || category == CharCategory.FORMAT || this == '\''

/**
 * Everything a program can read as "a new line" or "a new cell": every control character (tab,
 * line feed, carriage return, vertical tab, form feed, next line) and the two Unicode separators.
 */
private val BREAKS = Regex("[\\p{Cc}\\u2028\\u2029]+")

private val FORMULA_STARTS = setOf('=', '+', '-', '@')
