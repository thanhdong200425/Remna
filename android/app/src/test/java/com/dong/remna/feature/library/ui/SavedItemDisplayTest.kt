@file:OptIn(ExperimentalTime::class)

package com.dong.remna.feature.library.ui

import com.dong.remna.core.testing.SavedItemFixtures
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.time.ExperimentalTime

/**
 * What a saved item reads as in a list row. A note can have no title, no text or no link. A word
 * shows its part of speech in the app language.
 */
class SavedItemDisplayTest {

    @Test
    fun `a note with a title shows it, and the first line of its text under it`() {
        val note = SavedItemFixtures.note("n1", title = "Overnight oats", text = "½ cup oats\n½ cup milk")

        assertEquals("Overnight oats", savedItemTitle(note))
        assertEquals("½ cup oats", savedItemSubtitle(note))
    }

    /** The first line is the title then, so the row does not show it a second time. */
    @Test
    fun `a note with no title shows the first line of its text, and its link under it`() {
        val note = SavedItemFixtures.note(
            "n1",
            title = null,
            text = "\nWi-Fi: lumen2026\nPassword: tr33",
            links = listOf("https://example.com/wifi"),
        )

        assertEquals("Wi-Fi: lumen2026", savedItemTitle(note))
        assertEquals("https://example.com/wifi", savedItemSubtitle(note))
    }

    /** The link is the title then. The second line is the next link, and not the same link again. */
    @Test
    fun `a note with only links shows the first one, and the second one under it`() {
        val one = SavedItemFixtures.note("n1", title = null, text = null, links = listOf("https://example.com/a"))
        val two = one.copy(links = listOf("https://example.com/a", "https://example.org/b"))

        assertEquals("https://example.com/a", savedItemTitle(one))
        assertEquals("", savedItemSubtitle(one))
        assertEquals("https://example.org/b", savedItemSubtitle(two))
    }

    @Test
    fun `a note with a title and only a link shows the link under the title`() {
        val note = SavedItemFixtures.note("n1", title = "Docs", text = null, links = listOf("https://example.com/a"))

        assertEquals("Docs", savedItemTitle(note))
        assertEquals("https://example.com/a", savedItemSubtitle(note))
    }

    @Test
    fun `a note with only a text has an empty second line`() {
        val note = SavedItemFixtures.note("n1", title = null, text = "Wi-Fi: lumen2026", links = emptyList())

        assertEquals("Wi-Fi: lumen2026", savedItemTitle(note))
        assertEquals("", savedItemSubtitle(note))
    }

    @Test
    fun `a word shows its part of speech through the label of the app language`() {
        val word = SavedItemFixtures.word("w1", definition = "Có mặt ở khắp nơi.", partOfSpeech = "adjective")
        val vietnamese = mapOf("adjective" to "tính từ")

        assertEquals("tính từ · Có mặt ở khắp nơi.", savedItemSubtitle(word) { vietnamese[it] ?: it })
        // Without labels the stored English word shows.
        assertEquals("adjective · Có mặt ở khắp nơi.", savedItemSubtitle(word))
    }
}
