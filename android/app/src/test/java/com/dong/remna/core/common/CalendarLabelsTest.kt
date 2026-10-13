package com.dong.remna.core.common

import kotlinx.datetime.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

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
}
