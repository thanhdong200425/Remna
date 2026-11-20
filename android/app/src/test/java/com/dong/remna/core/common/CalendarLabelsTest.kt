@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.common

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** The labels that only the platform formatter can write. Each test names its locale. */
class CalendarLabelsTest {

    /** Home writes "Today · 19:00": the day is a word, so the label is the time alone. */
    @Test
    fun `the time alone follows the clock of the locale`() {
        val evening = LocalTime(19, 0)

        assertEquals("19:00", CalendarLabels.localTime(evening, Locale.UK))

        // The sign between "7:00" and "PM" is a narrow no-break space on a new JDK and a normal
        // space on an old one, so the test does not name it.
        val american = CalendarLabels.localTime(evening, Locale.US)
        assertTrue(american, american.startsWith("7:00") && american.endsWith("PM"))
    }

    /** The scan week starts on Monday 00:00 UTC. The Profile tab writes it in the zone of the phone. */
    @Test
    fun `the weekday and the time are those of the zone`() {
        val monday = Instant.parse("2026-10-19T00:00:00Z")

        assertEquals(
            "Monday, 07:00",
            CalendarLabels.weekdayAndTime(monday, TimeZone.of("Asia/Ho_Chi_Minh"), Locale.UK),
        )
        // West of UTC the same moment is still Sunday.
        assertEquals(
            "Sunday, 17:00",
            CalendarLabels.weekdayAndTime(monday, TimeZone.of("America/Los_Angeles"), Locale.UK),
        )
    }

    private val vietnamese = Locale.forLanguageTag("vi-VN")

    /** Vietnamese writes the day before the month: "28 thg 11", never "thg 11 28". */
    @Test
    fun `a Vietnamese date puts the day before the month`() {
        val label = requireNotNull(CalendarLabels.date("2026-11-28", vietnamese))

        assertTrue(label, label.endsWith(", 28 thg 11"))
        assertTrue(CalendarLabels.date("2026-11-28", Locale.US) == "Sat, Nov 28")
    }

    /** Java writes the time first in Vietnamese ("17:00 27 thg 11, 2026"). The app writes the date first. */
    @Test
    fun `a Vietnamese date and time puts the date first`() {
        val label = CalendarLabels.localDateTime(LocalDate(2026, 11, 27), LocalTime(17, 0), vietnamese)

        assertTrue(label, label.endsWith(" lúc 17:00"))
        assertTrue(label, label.startsWith("27 "))
        assertTrue(label, label.contains("2026"))
    }

    @Test
    fun `a full Vietnamese moment puts the weekday and the date first`() {
        val start = Instant.parse("2026-11-28T12:30:00Z")

        val label = CalendarLabels.instantFull(start, TimeZone.of("Asia/Ho_Chi_Minh"), vietnamese)

        assertTrue(label, label.endsWith(" lúc 19:30"))
        assertFalse(label, label.startsWith("lúc"))
        assertTrue(label, label.contains("28"))
        assertTrue(
            label,
            CalendarLabels.instantMedium(start, TimeZone.of("Asia/Ho_Chi_Minh"), vietnamese).endsWith(" lúc 19:30"),
        )
    }

    /** English keeps the localized styles of Java. */
    @Test
    fun `an English date and time is unchanged`() {
        val label = CalendarLabels.localDateTime(LocalDate(2026, 11, 27), LocalTime(17, 0), Locale.UK)

        assertEquals("27 Nov 2026, 17:00", label)
    }
}
