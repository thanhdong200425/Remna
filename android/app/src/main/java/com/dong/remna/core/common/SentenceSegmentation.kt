package com.dong.remna.core.common

import com.dong.remna.core.domain.vocabulary.VocabularyCandidate

/** One piece of the source sentence: either plain text, or a word the user can tap. */
sealed interface SentenceSegment {
    data class Text(val value: String) : SentenceSegment

    data class Candidate(val value: String, val candidate: VocabularyCandidate) : SentenceSegment
}

/**
 * The sentence split into segments, plus the candidates that are not in it.
 *
 * [unmatched] is usually a typed word: the user asked for a definition of something the screenshot
 * does not contain. The word-choice screen shows those as chips, because there is nowhere in the
 * sentence to tap for them.
 */
data class SentenceSegmentation(val segments: List<SentenceSegment>, val unmatched: List<VocabularyCandidate>)

/**
 * Splits the source sentence so each candidate can be tapped where it appears. Port of
 * `expo/src/lib/candidate-highlighting.ts`.
 *
 * Every occurrence is claimed at most once, so two candidates never highlight the same span.
 * Candidates are scanned in list order, and the first one to reach an occurrence keeps it.
 */
fun segmentSentence(sentence: String?, candidates: List<VocabularyCandidate>): SentenceSegmentation {
    if (sentence.isNullOrEmpty()) return SentenceSegmentation(emptyList(), candidates.toList())

    val folded = fold(sentence)
    val matches = mutableListOf<Match>()
    val unmatched = mutableListOf<VocabularyCandidate>()

    for (candidate in candidates) {
        val found = locate(folded, candidate.surfaceForm.lowercase(), matches)
        if (found == null) unmatched += candidate else matches += found.copy(candidate = candidate)
    }

    matches.sortBy { it.start }

    val segments = mutableListOf<SentenceSegment>()
    var cursor = 0
    for (match in matches) {
        if (match.start > cursor) {
            segments += SentenceSegment.Text(sentence.substring(cursor, match.start))
        }
        segments += SentenceSegment.Candidate(
            value = sentence.substring(match.start, match.end),
            candidate = requireNotNull(match.candidate),
        )
        cursor = match.end
    }
    if (cursor < sentence.length) segments += SentenceSegment.Text(sentence.substring(cursor))

    return SentenceSegmentation(segments, unmatched)
}

private data class Match(val start: Int, val end: Int, val candidate: VocabularyCandidate? = null)

/**
 * The lowercased sentence, plus the index in the original that produced each of its UTF-16 units.
 *
 * Lowercasing is not length-preserving — Turkish "İ" becomes "i" plus a combining dot — so an index
 * found in [text] cannot be used to slice the original. [offsets] maps it back, which keeps every
 * highlight on the characters the reader actually sees.
 *
 * [offsets] has one more entry than [text], so the end of a match at the very end still resolves.
 */
private class Folded(val text: String, val offsets: IntArray)

private fun fold(sentence: String): Folded {
    val text = StringBuilder(sentence.length)
    val offsets = ArrayList<Int>(sentence.length + 1)
    var index = 0

    // By code point, as `for (const character of sentence)` iterates in the Expo version.
    while (index < sentence.length) {
        val width = Character.charCount(sentence.codePointAt(index))
        // Root locale, not the device's. Expo uses `toLocaleLowerCase`, so a Turkish phone folds
        // "I" to "ı" there and stops matching English words. Root locale answers the same way
        // everywhere, and still expands "İ" the way this offsets map exists to handle.
        val lowered = sentence.substring(index, index + width).lowercase()
        repeat(lowered.length) { offsets += index }
        text.append(lowered)
        index += width
    }
    offsets += sentence.length

    return Folded(text.toString(), offsets.toIntArray())
}

/** False when the index falls inside one expanded character, never between two. */
private fun isCharacterBoundary(folded: Folded, index: Int): Boolean =
    index == 0 || folded.offsets[index] != folded.offsets[index - 1]

private fun locate(folded: Folded, needle: String, taken: List<Match>): Match? {
    if (needle.isEmpty()) return null

    val haystack = folded.text
    var from = 0
    while (from <= haystack.length - needle.length) {
        val found = haystack.indexOf(needle, from)
        if (found == -1) return null
        val after = found + needle.length

        val wholeWord =
            !isWordCharacter(haystack.getOrNull(found - 1)) && !isWordCharacter(haystack.getOrNull(after))
        val aligned = isCharacterBoundary(folded, found) && isCharacterBoundary(folded, after)
        if (wholeWord && aligned) {
            val start = folded.offsets[found]
            val end = folded.offsets[after]
            val free = taken.none { start < it.end && end > it.start }
            if (free) return Match(start, end)
        }

        from = found + 1
    }
    return null
}

// Deliberately not a letter test: treating "not punctuation and not whitespace" as a word character
// keeps accented and non-Latin scripts working, which is what the Expo regex does.
private const val PUNCTUATION = ".,;:!?()[]{}\"'“”‘’…—–/\\|@#$%^&*+=<>~`"

private fun isWordCharacter(value: Char?): Boolean = value != null && !value.isWhitespace() && value !in PUNCTUATION
