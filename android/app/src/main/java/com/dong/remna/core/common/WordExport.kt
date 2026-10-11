package com.dong.remna.core.common

import com.dong.remna.core.domain.library.SavedItem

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
 * The order is the order of [words]. The library gives them newest first.
 */
fun wordsAsTabSeparatedText(words: List<SavedItem.Word>): String =
    words.joinToString(separator = "\n") { word -> "${word.term.onOneLine()}\t${word.definition.onOneLine()}" }

private fun String.onOneLine(): String = replace(LINE_BREAKS_AND_TABS, " ").trim()

private val LINE_BREAKS_AND_TABS = Regex("[\\t\\r\\n]+")
