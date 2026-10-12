@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.domain.calendar

import com.dong.remna.core.testing.SavedItemFixtures
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

class ItemCalendarEventTest {

    /** 17:00 in Ho Chi Minh City is 10:00 UTC. The alert rings at the start. */
    @Test
    fun `a task with a due time is a 30 minute event with an alert at the start`() {
        val event = SavedItemFixtures.task("t1", title = "Send the report", note = "Ask Lan").calendarEvent()!!

        assertEquals(Instant.parse("2026-09-11T10:00:00Z").toEpochMilliseconds(), event.startAtEpochMillis)
        assertEquals(Instant.parse("2026-09-11T10:30:00Z").toEpochMilliseconds(), event.endAtEpochMillis)
        assertEquals("Asia/Ho_Chi_Minh", event.timeZone)
        assertEquals("Send the report", event.title)
        assertEquals("Ask Lan", event.notes)
        assertEquals(0, event.reminderMinutesBeforeStart)
        assertFalse(event.allDay)
    }

    /** All-day events start and end at midnight UTC, in the zone named "UTC". */
    @Test
    fun `a task with only a due date is an all-day event with no alert`() {
        val event = SavedItemFixtures.task("t1", dueTime = null).calendarEvent()!!

        assertTrue(event.allDay)
        assertEquals(Instant.parse("2026-09-11T00:00:00Z").toEpochMilliseconds(), event.startAtEpochMillis)
        assertEquals(Instant.parse("2026-09-12T00:00:00Z").toEpochMilliseconds(), event.endAtEpochMillis)
        assertEquals("UTC", event.timeZone)
        assertNull(event.reminderMinutesBeforeStart)
    }

    @Test
    fun `a task with no due date has no event`() {
        assertNull(SavedItemFixtures.task("t1", dueDate = null, dueTime = null).calendarEvent())
    }

    @Test
    fun `a reminder is a 30 minute event with an alert at the start`() {
        val event = SavedItemFixtures.reminder("r1", date = LocalDate(2026, 10, 12)).calendarEvent()

        assertEquals(Instant.parse("2026-10-12T11:00:00Z").toEpochMilliseconds(), event.startAtEpochMillis)
        assertEquals(Instant.parse("2026-10-12T11:30:00Z").toEpochMilliseconds(), event.endAtEpochMillis)
        assertEquals(0, event.reminderMinutesBeforeStart)
    }
}
