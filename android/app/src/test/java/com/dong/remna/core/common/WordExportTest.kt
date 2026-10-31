package com.dong.remna.core.common

import com.dong.remna.core.testing.SavedItemFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    /**
     * A spreadsheet in an East Asian language reads the full-width signs as the plain ones. The
     * check must read them the same way, or a value passes here and still runs there.
     */
    @Test
    fun `the full-width forms of the four signs count too`() {
        val words = listOf(
            SavedItemFixtures.word("w1", term = "\uFF1D1+1", definition = "\uFF0B1"),
            SavedItemFixtures.word("w2", term = "\uFF0D1", definition = "\uFF20SUM(A1)"),
        )

        assertEquals(
            "'\uFF1D1+1\t'\uFF0B1\n'\uFF0D1\t'\uFF20SUM(A1)",
            wordsAsTabSeparatedText(words),
        )
    }

    /** A program can drop these before it reads the cell, so the sign after them decides. */
    @Test
    fun `a sign behind an invisible character is caught`() {
        val zeroWidthSpace = "\u200B"
        val byteOrderMark = "\uFEFF"
        val word = SavedItemFixtures.word(
            "w1",
            term = "$zeroWidthSpace=1+1",
            definition = "$byteOrderMark\u0000@SUM(A1)",
        )

        // The value itself is not cut. The quote goes right in front of the sign: a reader that
        // drops the invisible character then starts the cell with the quote.
        assertEquals("$zeroWidthSpace'=1+1\t$byteOrderMark '@SUM(A1)", wordsAsTabSeparatedText(listOf(word)))
    }

    /** A spreadsheet removes the quotes of a quoted field first, and then sees the sign. */
    @Test
    fun `a sign inside quotes is caught, and a value never starts with a quote`() {
        val words = listOf(
            SavedItemFixtures.word("w1", term = "\"=1+1\"", definition = "'=1+1"),
            SavedItemFixtures.word("w2", term = "\"quoted\" word", definition = "say \"hello\""),
        )

        assertEquals(
            "'\"=1+1\"\t''=1+1\n'\"quoted\" word\tsay \"hello\"",
            wordsAsTabSeparatedText(words),
        )
    }

    /**
     * A program can read each of these as "a new line". A formula after one of them would then be
     * the start of a new cell.
     */
    @Test
    fun `every kind of line break becomes a space`() {
        val breaks = listOf("\u000B", "\u000C", "\u0085", "\u2028", "\u2029", "\r")
        for (lineBreak in breaks) {
            val word = SavedItemFixtures.word("w1", term = "safe$lineBreak=1+1", definition = "one${lineBreak}two")

            assertEquals("safe =1+1\tone two", wordsAsTabSeparatedText(listOf(word)))
        }
    }

    /**
     * The user can save the text as a `.csv` file. A spreadsheet then splits a line at commas or
     * semicolons, not at the tab, and the text after one of them is the start of a cell.
     */
    @Test
    fun `a sign right after a comma or a semicolon is caught`() {
        val words = listOf(
            SavedItemFixtures.word("w1", term = "nice,=1+1", definition = "good; @SUM(A1), \"=2\""),
            SavedItemFixtures.word("w2", term = "a\uFF0C\uFF1D1", definition = "from -5 to +5, -ing form"),
        )

        assertEquals(
            "nice,'=1+1\tgood; '@SUM(A1), '\"=2\"\na\uFF0C'\uFF1D1\tfrom -5 to +5, '-ing form",
            wordsAsTabSeparatedText(words),
        )
    }

    /**
     * Anki can read an imported field as HTML and run a script in it. The full-width signs look the
     * same to a person and are no HTML for any program.
     */
    @Test
    fun `html brackets become full-width signs`() {
        val word = SavedItemFixtures.word(
            "w1",
            term = "<script>alert(1)</script>",
            definition = "a < b > c <img src=x onerror=y>",
        )

        assertEquals(
            "\uFF1Cscript\uFF1Ealert(1)\uFF1C/script\uFF1E\ta \uFF1C b \uFF1E c \uFF1Cimg src=x onerror=y\uFF1E",
            wordsAsTabSeparatedText(listOf(word)),
        )
    }

    /** Anki plays a sound tag as a file and runs a latex tag as LaTeX. Other brackets are only text. */
    @Test
    fun `the bracket of an Anki tag changes, and other brackets stay`() {
        val words = listOf(
            SavedItemFixtures.word(
                "w1",
                term = "[sound:x.mp3]",
                definition = "[latex]\\input{a}[/latex] [\$]x[/\$] [\$\$]y[/\$\$]",
            ),
            SavedItemFixtures.word("w2", term = "[SOUND:x] [Anki:tts]", definition = "[informal] very good [1]"),
        )

        assertEquals(
            "\uFF3Bsound:x.mp3]\t\uFF3Blatex]\uFF3Cinput{a}\uFF3B/latex] " +
                "\uFF3B\$]x\uFF3B/\$] \uFF3B\$\$]y\uFF3B/\$\$]\n" +
                "\uFF3BSOUND:x] \uFF3BAnki:tts]\t[informal] very good [1]",
            wordsAsTabSeparatedText(words),
        )
    }

    /**
     * Anki runs MathJax on the text between a backslash with a bracket and its closing pair, and a
     * MathJax command can make a link that runs a script. Every start sign and every command needs a
     * backslash, so no backslash stays.
     */
    @Test
    fun `a backslash becomes its full-width form, so no MathJax can start`() {
        val words = listOf(
            SavedItemFixtures.word(
                "w1",
                term = "\\(\\href{javascript:alert(1)}{tap}\\)",
                definition = "\\[x\\] \\begin{equation}y\\end{equation}",
            ),
            SavedItemFixtures.word("w2", term = "C:\\Users", definition = "(informal) a folder"),
        )

        val text = wordsAsTabSeparatedText(words)

        assertEquals(
            "\uFF3C(\uFF3Chref{javascript:alert(1)}{tap}\uFF3C)\t\uFF3C[x\uFF3C] " +
                "\uFF3Cbegin{equation}y\uFF3Cend{equation}\n" +
                "C:\uFF3CUsers\t(informal) a folder",
            text,
        )
        assertFalse(text.contains('\\'))
    }

    /**
     * With "Allow HTML in fields" on, Anki turns an entity into its character before MathJax reads
     * the card. An entity for character 92 would then be a backslash again. A browser reads a
     * numbered entity with no ";" at its end too.
     */
    @Test
    fun `an entity cannot bring a backslash back`() {
        val word = SavedItemFixtures.word(
            "w1",
            term = "&#92;(x&#92;) &#x5c;(y&#X5C;) &bsol;(z&bsol;)",
            definition = "&#92(a&#92) &#0092[b&#x5C]",
        )

        assertEquals(
            "\uFF06#92;(x\uFF06#92;) \uFF06#x5c;(y\uFF06#X5C;) \uFF06bsol;(z\uFF06bsol;)\t" +
                "\uFF06#92(a\uFF06#92) \uFF06#0092[b\uFF06#x5C]",
            wordsAsTabSeparatedText(listOf(word)),
        )
    }

    /** Only the "&" that starts an entity changes. A normal word or sentence keeps its "&". */
    @Test
    fun `an ampersand that starts no entity stays`() {
        val word = SavedItemFixtures.word("w1", term = "R&D", definition = "salt & pepper; AT&T & co")

        assertEquals("R&D\tsalt & pepper; AT&T & co", wordsAsTabSeparatedText(listOf(word)))
    }

    /**
     * A reader drops a byte order mark at the start of a file. A "#" behind one is then the first
     * character of the line, so the check must see it there too.
     */
    @Test
    fun `a hash behind an invisible character, or in its full-width form, is caught`() {
        val byteOrderMark = "\uFEFF"
        val words = listOf(
            SavedItemFixtures.word("w1", term = "$byteOrderMark#html:true", definition = "x"),
            SavedItemFixtures.word("w2", term = "\uFF03html:true", definition = "x"),
        )

        assertEquals("$byteOrderMark'#html:true\tx\n'\uFF03html:true\tx", wordsAsTabSeparatedText(words))
    }

    /** Only the first value of a line can be a note for Anki. A hash after a comma is only text. */
    @Test
    fun `a hash after a comma changes nothing`() {
        val word = SavedItemFixtures.word("w1", term = "tags,#one", definition = "x; #two")

        assertEquals("tags,#one\tx; #two", wordsAsTabSeparatedText(listOf(word)))
    }

    /**
     * An invisible character outside the first 65,536 is two `Char` values. The check reads code
     * points, so it sees one invisible character and then the sign.
     */
    @Test
    fun `a sign behind an invisible character of two chars is caught`() {
        val languageTag = String(Character.toChars(0xE0001))
        val variationSelector = "\uFE0F"
        val word = SavedItemFixtures.word("w1", term = "$languageTag=1+1", definition = "$variationSelector@SUM(A1)")

        assertEquals("$languageTag'=1+1\t$variationSelector'@SUM(A1)", wordsAsTabSeparatedText(listOf(word)))
    }

    /** One character that stands for two equals signs. In its plain form it starts with "=". */
    @Test
    fun `a character whose plain form starts with a sign is caught`() {
        val twoEquals = "\u2A75"
        val word = SavedItemFixtures.word("w1", term = "${twoEquals}1", definition = "x")

        assertEquals("'${twoEquals}1\tx", wordsAsTabSeparatedText(listOf(word)))
    }

    /** Anki reads a line that starts with "#" as a note about the file, for example "#html:true". */
    @Test
    fun `a word that starts with a hash gets a quote, and a hash elsewhere changes nothing`() {
        val words = listOf(
            SavedItemFixtures.word("w1", term = "#html:true", definition = "#1 in the list"),
            SavedItemFixtures.word("w2", term = "C#", definition = "a language, #2"),
        )

        assertEquals(
            "'#html:true\t#1 in the list\nC#\ta language, #2",
            wordsAsTabSeparatedText(words),
        )
    }

    /** Only the start of a cell decides. A normal word or sentence is never changed. */
    @Test
    fun `a sign inside a value changes nothing`() {
        val word = SavedItemFixtures.word("w1", term = "well-known", definition = "a = b, e-mail @ work, 1 + 1")

        assertEquals("well-known\ta = b, e-mail @ work, 1 + 1", wordsAsTabSeparatedText(listOf(word)))
    }

    @Test
    fun `comma and custom separators preserve content and cell sanitization`() {
        val word = SavedItemFixtures.word("w1", term = "a,b", definition = "good; @SUM(A1) | fine")
        assertEquals("a,b,good; '@SUM(A1) | fine", wordsAsSeparatedText(listOf(word), ","))
        assertEquals("a,b|good; '@SUM(A1) | fine", wordsAsSeparatedText(listOf(word), "|"))
    }

    @Test
    fun `custom separators preserve card ordering and newlines`() {
        val words = listOf(
            SavedItemFixtures.word("1", term = "a", definition = "one"),
            SavedItemFixtures.word("2", term = "b", definition = "two"),
        )
        assertEquals("a;one\nb;two", wordsAsSeparatedText(words, ";"))
        assertEquals("a one\nb two", wordsAsSeparatedText(words, " "))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `invalid separators are refused at the formatter boundary`() {
        wordsAsSeparatedText(emptyList(), "\n")
    }

    @Test
    fun `no words gives an empty text`() {
        assertEquals("", wordsAsTabSeparatedText(emptyList()))
    }
}
