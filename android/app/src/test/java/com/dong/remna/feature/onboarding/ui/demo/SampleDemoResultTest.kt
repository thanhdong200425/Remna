package com.dong.remna.feature.onboarding.ui.demo

import com.dong.remna.core.common.SampleChat
import com.dong.remna.core.common.SampleContent
import com.dong.remna.core.domain.analysis.SampleKind
import com.dong.remna.core.domain.language.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SampleDemoResultTest {

    /** A Wednesday. The sample event is on the Saturday of next week. */
    private val today = LocalDate.of(2026, 11, 25)

    @Test
    fun `the English event matches the poster`() {
        val result = sampleDemoResult(SampleKind.Event, today, AppLanguage.English) as SampleDemoResult.Event

        assertEquals("Northside Design Meetup", result.title)
        assertEquals("Saturday, December 5, 2026", result.date)
        assertEquals(SampleContent.EVENT_TIME, result.time)
        assertEquals(SampleContent.EVENT_PLACE, result.place)
    }

    @Test
    fun `the Vietnamese event matches the chat`() {
        val result = sampleDemoResult(SampleKind.Event, today, AppLanguage.Vietnamese) as SampleDemoResult.Event

        assertEquals(SampleChat.EVENT_TITLE, result.title)
        assertEquals("Thứ Bảy, 5/12", result.date)
        assertEquals(SampleChat.PLACE, result.place)
        // The chat names the date and the place the result shows.
        val chat = SampleChat.messages(today).joinToString(" ") { it.text }
        assertTrue(result.date in chat)
        assertTrue(result.place in chat)
    }

    @Test
    fun `the word is the highlighted word, with the sentence it is in`() {
        for (language in AppLanguage.entries) {
            val result = sampleDemoResult(SampleKind.Word, today, language) as SampleDemoResult.Word

            assertEquals("skepticism", result.word)
            assertEquals(SampleContent.ARTICLE_PARAGRAPHS[1], result.sentence)
        }
    }
}
