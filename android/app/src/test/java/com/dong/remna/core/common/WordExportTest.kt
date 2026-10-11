package com.dong.remna.core.common

import com.dong.remna.core.testing.SavedItemFixtures
import org.junit.Assert.assertEquals
import org.junit.Test

class WordExportTest {

    /** The form the Quizlet import reads: a tab inside a card, a new line between cards. */
    @Test
    fun `one line per word, the word then the definition`() {
        val words = listOf(
            SavedItemFixtures.word("w1", term = "ephemeral", definition = "Lasting for a very short time."),
            SavedItemFixtures.word("w2", term = "resilient", definition = "Able to recover quickly."),
        )

        assertEquals(
            "ephemeral\tLasting for a very short time.\nresilient\tAble to recover quickly.",
            wordsAsTabSeparatedText(words),
        )
    }

    /** A tab or a line break inside a value would start a new column or a new card. */
    @Test
    fun `a tab or a line break inside a value becomes one space`() {
        val word = SavedItemFixtures.word(
            "w1",
            term = " take\toff ",
            definition = "To leave the ground.\r\n\nTo remove clothes.",
        )

        assertEquals("take off\tTo leave the ground. To remove clothes.", wordsAsTabSeparatedText(listOf(word)))
    }

    /** Only the word and its definition go out. The example and the sentence stay in Remnas. */
    @Test
    fun `the other fields of a word are not exported`() {
        val word = SavedItemFixtures.word(
            "w1",
            term = "fleeting",
            definition = "Lasting a short time.",
            example = "A fleeting smile.",
            sourceSentence = "She gave a fleeting smile.",
        )

        assertEquals("fleeting\tLasting a short time.", wordsAsTabSeparatedText(listOf(word)))
    }

    @Test
    fun `the words keep the order they were given in`() {
        val words = listOf("c", "a", "b").map { SavedItemFixtures.word(it, term = it, definition = "x") }

        assertEquals("c\tx\na\tx\nb\tx", wordsAsTabSeparatedText(words))
    }

    /**
     * A spreadsheet runs a pasted cell that starts with one of these four signs as a formula. The
     * text can come from a screenshot of a message another person wrote.
     */
    @Test
    fun `a value that starts like a formula gets a quote in front`() {
        val words = listOf(
            SavedItemFixtures.word("w1", term = "=HYPERLINK(\"http://example.test\")", definition = "+1 for this"),
            SavedItemFixtures.word("w2", term = "@mention", definition = "-ness: a suffix"),
        )

        assertEquals(
            "'=HYPERLINK(\"http://example.test\")\t'+1 for this\n'@mention\t'-ness: a suffix",
            wordsAsTabSeparatedText(words),
        )
    }

    /** The sign is hidden behind a tab or a line break, which the export removes first. */
    @Test
    fun `a formula behind a tab or a line break is caught too`() {
        val word = SavedItemFixtures.word("w1", term = "\t=1+1", definition = "\n  @SUM(A1:A9)")

        assertEquals("'=1+1\t'@SUM(A1:A9)", wordsAsTabSeparatedText(listOf(word)))
    }

    /** Only the first character decides. A normal word or sentence is never changed. */
    @Test
    fun `a sign inside a value changes nothing`() {
        val word = SavedItemFixtures.word("w1", term = "well-known", definition = "a = b, e-mail @ work, 1 + 1")

        assertEquals("well-known\ta = b, e-mail @ work, 1 + 1", wordsAsTabSeparatedText(listOf(word)))
    }

    @Test
    fun `no words gives an empty text`() {
        assertEquals("", wordsAsTabSeparatedText(emptyList()))
    }
}
