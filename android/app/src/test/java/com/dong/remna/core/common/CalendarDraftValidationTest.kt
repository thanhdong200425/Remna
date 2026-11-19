package com.dong.remna.core.common

import com.dong.remna.core.domain.calendar.CalendarDraft
import com.dong.remna.core.domain.calendar.CalendarField
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Ported from `expo/src/lib/__tests__/calendar-draft-validation-test.ts`, plus the two rules this
 * version borrows from the server: a wall-clock time that does not exist in the draft's zone, and a
 * cross-field comparison resolved through that zone rather than done on raw strings.
 */
class CalendarDraftValidationTest {

    @Test
    fun `accepts a complete reviewed draft`() {
        assertEquals(emptyMap<CalendarField, FieldMessage>(), validateCalendarDraft(validDraft()))
    }

    /** Nothing is filled in on the user's behalf — a missing field is an error, not a default. */
    @Test
    fun `requires title, date, and time without inventing values`() {
        val errors = validateCalendarDraft(validDraft(title = null, startDate = null, startTime = null))

        assertEquals(FieldMessage.Key.TitleRequired, errors[CalendarField.Title])
        assertEquals(FieldMessage.Key.StartDateRequired, errors[CalendarField.StartDate])
        assertEquals(FieldMessage.Key.StartTimeRequired, errors[CalendarField.StartTime])
    }

    @Test
    fun `rejects invalid dates, timezones and reminders`() {
        val errors = validateCalendarDraft(
            validDraft(startDate = "2026-02-30", timeZone = "Local time", reminder = 10_081),
        )

        assertEquals(FieldMessage.Key.DateFormat, errors[CalendarField.StartDate])
        assertEquals(FieldMessage.Key.TimeZoneInvalid, errors[CalendarField.TimeZone])
        assertEquals(FieldMessage.Key.ReminderOutOfRange, errors[CalendarField.ReminderMinutesBeforeStart])
    }

    @Test
    fun `rejects an end that does not follow the start`() {
        assertEquals(
            FieldMessage.Key.EndBeforeStart,
            validateCalendarDraft(validDraft(endTime = "09:00"))[CalendarField.EndTime],
        )
    }

    @Test
    fun `rejects an end equal to the start`() {
        assertEquals(
            FieldMessage.Key.EndBeforeStart,
            validateCalendarDraft(validDraft(endTime = "09:30"))[CalendarField.EndTime],
        )
    }

    // --- lengths ---

    @Test
    fun `accepts a title at the limit and rejects one past it`() {
        assertNull(validateCalendarDraft(validDraft(title = "a".repeat(200)))[CalendarField.Title])
        assertEquals(
            FieldMessage.Key.TitleTooLong,
            validateCalendarDraft(validDraft(title = "a".repeat(201)))[CalendarField.Title],
        )
    }

    /** Measured untrimmed, as Expo does. Trimming here would reject a draft the server accepts. */
    @Test
    fun `measures location and notes without trimming`() {
        assertEquals(
            FieldMessage.Key.LocationTooLong,
            validateCalendarDraft(validDraft(location = " ".repeat(501)))[CalendarField.Location],
        )
        assertEquals(
            FieldMessage.Key.NotesTooLong,
            validateCalendarDraft(validDraft(notes = " ".repeat(5_001)))[CalendarField.Notes],
        )
    }

    @Test
    fun `accepts the reminder range boundaries`() {
        assertNull(validateCalendarDraft(validDraft(reminder = 0))[CalendarField.ReminderMinutesBeforeStart])
        assertNull(validateCalendarDraft(validDraft(reminder = 10_080))[CalendarField.ReminderMinutesBeforeStart])
    }

    // --- the zone-resolved rules ---

    /**
     * 02:30 on 2026-03-08 never happens in New York. The server refuses it; so does this, in the
     * server's own words, instead of letting the zone quietly move the event to another hour.
     */
    @Test
    fun `rejects a start inside the skipped hour`() {
        val errors = validateCalendarDraft(
            validDraft(
                startDate = "2026-03-08",
                startTime = "02:30",
                endDate = "2026-03-08",
                endTime = "04:00",
                timeZone = "America/New_York",
            ),
        )

        assertEquals(FieldMessage.Key.LocalStartInvalid, errors[CalendarField.StartDate])
    }

    @Test
    fun `rejects an end inside the skipped hour`() {
        val errors = validateCalendarDraft(
            validDraft(
                startDate = "2026-03-08",
                startTime = "01:00",
                endDate = "2026-03-08",
                endTime = "02:30",
                timeZone = "America/New_York",
            ),
        )

        assertEquals(FieldMessage.Key.LocalEndInvalid, errors[CalendarField.EndDate])
    }

    /** The repeated hour is accepted, because Luxon accepts it server-side. */
    @Test
    fun `accepts a start inside the repeated hour`() {
        val errors = validateCalendarDraft(
            validDraft(
                startDate = "2026-11-01",
                startTime = "01:30",
                endDate = "2026-11-01",
                endTime = "03:00",
                timeZone = "America/New_York",
            ),
        )

        assertEquals(emptyMap<CalendarField, FieldMessage>(), errors)
    }

    /** A bad zone stops the comparison rather than producing a second, misleading error under it. */
    @Test
    fun `does not report an ordering problem when the zone itself is wrong`() {
        val errors = validateCalendarDraft(validDraft(timeZone = "Local time", endTime = "09:00"))

        assertEquals(FieldMessage.Key.TimeZoneInvalid, errors[CalendarField.TimeZone])
        assertNull(errors[CalendarField.EndTime])
    }

    /** With a zone in play, a 61-minute gap on the clock can be one real minute — and still valid. */
    @Test
    fun `accepts a one-minute event that spans the skipped hour`() {
        val errors = validateCalendarDraft(
            validDraft(
                startDate = "2026-03-08",
                startTime = "01:59",
                endDate = "2026-03-08",
                endTime = "03:00",
                timeZone = "America/New_York",
            ),
        )

        assertTrue(errors.isEmpty())
    }

    @Suppress("LongParameterList")
    private fun validDraft(
        title: String? = "Team planning",
        startDate: String? = "2026-09-02",
        startTime: String? = "09:30",
        endDate: String? = "2026-09-02",
        endTime: String? = "10:30",
        timeZone: String = "Asia/Ho_Chi_Minh",
        location: String? = null,
        notes: String? = null,
        reminder: Int? = null,
    ) = CalendarDraft(
        title = title,
        startDate = startDate,
        startTime = startTime,
        endDate = endDate,
        endTime = endTime,
        timeZone = timeZone,
        location = location,
        notes = notes,
        reminderMinutesBeforeStart = reminder,
    )
}
