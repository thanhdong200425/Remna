package com.dong.remna.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

class SampleContentTest {

    /** Every weekday, so a sample saved on any day of the week lands on a Saturday 6 to 12 days out. */
    @Test
    fun `the event is always a Saturday between 6 and 12 days ahead`() {
        val monday = LocalDate.of(2026, 9, 21)
        (0L until 7L).map(monday::plusDays).forEach { today ->
            val date = SampleContent.eventDate(today)
            val daysAhead = ChronoUnit.DAYS.between(today, date)

            assertEquals("from $today", DayOfWeek.SATURDAY, date.dayOfWeek)
            assertTrue("from $today it is $daysAhead days ahead", daysAhead in 6..12)
        }
    }

    /** A sample saved late on a Friday must not be tomorrow's event. */
    @Test
    fun `a Friday gets the Saturday of next week, not tomorrow`() {
        assertEquals(LocalDate.of(2026, 10, 3), SampleContent.eventDate(LocalDate.of(2026, 9, 25)))
    }

    @Test
    fun `the date crosses a year boundary`() {
        assertEquals(LocalDate.of(2027, 1, 9), SampleContent.eventDate(LocalDate.of(2026, 12, 28)))
    }

    /** The year is printed, so the model does not have to guess it. */
    @Test
    fun `the label is English and carries the year`() {
        assertEquals("Saturday, October 3, 2026", SampleContent.eventDateLabel(LocalDate.of(2026, 9, 23)))
    }

    /** The Vietnamese chat names the same Saturday as the English poster. */
    @Test
    fun `the Vietnamese chat date is the Saturday of next week, written the Vietnamese way`() {
        assertEquals("Thứ Bảy, 3/10", SampleChat.eventDateLabel(LocalDate.of(2026, 9, 23)))
        assertEquals("Thứ Bảy, 28/11", SampleChat.eventDateLabel(LocalDate.of(2026, 11, 19)))
    }

    /** The AI needs the day, the time and the place in the messages to build the event. */
    @Test
    fun `the chat holds the date, the time and the place`() {
        val text = SampleChat.messages(LocalDate.of(2026, 9, 23)).joinToString("\n") { it.text }

        assertTrue(text, text.contains("Thứ Bảy, 3/10"))
        assertTrue(text, text.contains("3 giờ chiều"))
        assertTrue(text, text.contains(SampleChat.PLACE))
    }
}
