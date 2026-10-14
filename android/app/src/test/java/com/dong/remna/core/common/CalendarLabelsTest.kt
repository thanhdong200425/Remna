@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.common

import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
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
}
