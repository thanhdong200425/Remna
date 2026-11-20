package com.dong.remna.core.common

import com.dong.remna.core.domain.calendar.CalendarDraft
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/**
 * Ported from `expo/src/lib/__tests__/calendar-datetime-test.ts`, plus the cases that only exist
 * because this version resolves through the draft's timezone.
 *
 * Two zones carry the whole suite. `Asia/Ho_Chi_Minh` has never observed daylight saving, so it is
 * the control: there, wall-clock arithmetic and instant arithmetic agree, and every ported Jest
 * assertion holds unchanged. `America/New_York` is where they part company, and where the Expo
 * implementation is wrong.
 */
class CalendarDateTimeTest {

    // --- parsing ---

    @Test
    fun `parseIsoDate accepts a real calendar date`() {
        assertEquals("2026-09-08", parseIsoDate("2026-09-08")?.toString())
    }

    /** February 30th parses fine as three numbers. Only a range check catches it. */
    @Test
    fun `parseIsoDate rejects a rolled-over date`() {
        assertNull(parseIsoDate("2026-02-30"))
    }

    @Test
    fun `parseIsoDate rejects the wrong shape`() {
        assertNull(parseIsoDate("8/9/2026"))
        assertNull(parseIsoDate(null))
    }

    @Test
    fun `parseClockTime accepts 24-hour time`() {
        assertEquals("09:00", parseClockTime("09:00")?.let(::toClockTime))
        assertEquals("23:59", parseClockTime("23:59")?.let(::toClockTime))
    }

    /** The zero-padded hour is the API's regex, not a preference — `9:00` is a 422 on the wire. */
    @Test
    fun `parseClockTime rejects out-of-range values`() {
        assertNull(parseClockTime("24:00"))
        assertNull(parseClockTime("9:00"))
    }

    // --- picker seeding ---

    @Test
    fun `pickerDateTime round-trips the draft components without shifting them`() {
        val picked = pickerDateTime("2026-09-08", "09:00", NOW)
        assertEquals("2026-09-08", toIsoDate(picked.date))
        assertEquals("09:00", toClockTime(picked.time))
    }

    /** The minutes are deliberately dropped: 14:30 is an odd default to offer for an event. */
    @Test
    fun `pickerDateTime falls back to the reference date when the draft is empty`() {
        val picked = pickerDateTime(null, null, NOW)
        assertEquals("2026-09-05", toIsoDate(picked.date))
        assertEquals("14:00", toClockTime(picked.time))
    }

    @Test
    fun `pickerDateTime keeps a valid half of the pair`() {
        assertEquals("14:00", toClockTime(pickerDateTime("2026-09-08", null, NOW).time))
        assertEquals("2026-09-05", toIsoDate(pickerDateTime(null, "07:15", NOW).date))
    }

    // --- span ---

    @Test
    fun `span measures across a day boundary`() {
        assertEquals(45.minutes, span(draft("2026-09-08", "23:30", "2026-09-09", "00:15")))
    }

    @Test
    fun `span is null when either side is incomplete`() {
        assertNull(span(draft("2026-09-08", null, "2026-09-08", "10:00")))
    }

    /** The form has to be able to describe a backwards event so the validator can reject it. */
    @Test
    fun `span is negative when the end precedes the start`() {
        assertEquals((-60).minutes, span(draft("2026-09-08", "10:00", "2026-09-08", "09:00")))
    }

    @Test
    fun `span is null when the timezone is not a zone`() {
        assertNull(span(draft("2026-09-08", "09:00", "2026-09-08", "10:00", zone = "Mars/Olympus")))
    }

    // --- formatDuration ---

    @Test
    fun `formatDuration formats minutes, hours and days`() {
        assertEquals("45 min", formatDuration(45.minutes))
        assertEquals("1 hr", formatDuration(60.minutes))
        assertEquals("1 hr 30 min", formatDuration(90.minutes))
        assertEquals("2 d", formatDuration(48.hours))
        assertEquals("1 d 1 hr", formatDuration(25.hours))
    }

    @Test
    fun `formatDuration writes the unit words it is given`() {
        val vietnamese = DurationUnits(minutes = "phút", hours = "giờ", days = "ngày")

        assertEquals("45 phút", formatDuration(45.minutes, vietnamese))
        assertEquals("2 giờ 30 phút", formatDuration(150.minutes, vietnamese))
        assertEquals("1 ngày 1 giờ", formatDuration(25.hours, vietnamese))
    }

    /** The days branch drops leftover minutes. Expo does, and the Jest suite pins it. */
    @Test
    fun `formatDuration drops leftover minutes past a day`() {
        assertEquals("1 d 1 hr", formatDuration(25.hours + 30.minutes))
    }

    @Test
    fun `formatDuration hides a non-positive duration`() {
        assertNull(formatDuration(Duration.ZERO))
        assertNull(formatDuration((-60).minutes))
        assertNull(formatDuration(null))
    }

    // --- shiftedEnd ---

    @Test
    fun `shiftedEnd shifts within the same day`() {
        val shifted = shiftedEnd("2026-09-08", "09:00", 90.minutes, SAIGON)
        assertEquals("2026-09-08", toIsoDate(shifted!!.date))
        assertEquals("10:30", toClockTime(shifted.time))
    }

    @Test
    fun `shiftedEnd rolls over midnight`() {
        val shifted = shiftedEnd("2026-09-08", "23:30", 60.minutes, SAIGON)
        assertEquals("2026-09-09", toIsoDate(shifted!!.date))
        assertEquals("00:30", toClockTime(shifted.time))
    }

    @Test
    fun `shiftedEnd shifts backwards`() {
        val shifted = shiftedEnd("2026-09-08", "00:15", (-30).minutes, SAIGON)
        assertEquals("2026-09-07", toIsoDate(shifted!!.date))
        assertEquals("23:45", toClockTime(shifted.time))
    }

    @Test
    fun `shiftedEnd is null on an invalid pair`() {
        assertNull(shiftedEnd("2026-13-01", "09:00", 30.minutes, SAIGON))
        assertNull(shiftedEnd("2026-09-08", "9:00", 30.minutes, SAIGON))
    }

    // --- the zone-resolved cases: why this file is not Expo's ---

    /** The control. No transition, so two days of wall clock are two days of elapsed time. */
    @Test
    fun `a two-day span in a zone without daylight saving is exactly 48 hours`() {
        val held = span(draft("2026-09-06", "23:00", "2026-09-08", "23:00"))
        assertEquals(48.hours, held)
        assertEquals("PT48H", held?.toIsoString())
        assertEquals("2 d", formatDuration(held))
    }

    /**
     * New York springs forward at 02:00 on 2026-03-08, so the same two wall-clock days are 47 real
     * hours. The Android event created from the server's instants really is 47 hours long, and this
     * is the number the draft's summary line has to show.
     */
    @Test
    fun `the same wall-clock span loses an hour across spring forward`() {
        val held = span(draft("2026-03-07", "23:00", "2026-03-09", "23:00", zone = NEW_YORK_ID))
        assertEquals(47.hours, held)
        assertEquals("PT47H", held?.toIsoString())
        assertEquals("1 d 23 hr", formatDuration(held))
    }

    /** And gains one when the clocks go back, at 02:00 on 2026-11-01. */
    @Test
    fun `the same wall-clock span gains an hour across fall back`() {
        val held = span(draft("2026-10-31", "23:00", "2026-11-02", "23:00", zone = NEW_YORK_ID))
        assertEquals(49.hours, held)
        assertEquals("PT49H", held?.toIsoString())
        assertEquals("2 d 1 hr", formatDuration(held))
    }

    /**
     * 01:59 to 03:00 looks like an hour and a minute on a wall clock, and is one minute in reality,
     * because the hour in between never happens. Expo prints "1 hr 1 min" here.
     */
    @Test
    fun `a span across the skipped hour is measured in real time, not clock faces`() {
        val held = span(draft("2026-03-08", "01:59", "2026-03-08", "03:00", zone = NEW_YORK_ID))
        assertEquals(1.minutes, held)
        assertEquals("1 min", formatDuration(held))
    }

    /** Moving the start keeps the event's real length, so the end lands where the clock says it should. */
    @Test
    fun `shiftedEnd holds elapsed time across a transition`() {
        val shifted = shiftedEnd("2026-03-07", "23:00", 48.hours, NEW_YORK)
        assertEquals("2026-03-10", toIsoDate(shifted!!.date))
        assertEquals("00:00", toClockTime(shifted.time))
    }

    // --- times that do not exist ---

    @Test
    fun `a wall-clock time inside the skipped hour does not exist`() {
        assertFalse(existsIn(LocalDateTime.parse("2026-03-08T02:30"), NEW_YORK))
    }

    @Test
    fun `the same wall-clock time exists in a zone with no transition`() {
        assertTrue(existsIn(LocalDateTime.parse("2026-03-08T02:30"), SAIGON))
    }

    /** Repeated times are fine: Luxon accepts them server-side, so accepting them keeps the two in step. */
    @Test
    fun `a repeated wall-clock time still exists`() {
        assertTrue(existsIn(LocalDateTime.parse("2026-11-01T01:30"), NEW_YORK))
    }

    @Test
    fun `a span starting inside the skipped hour is refused rather than quietly moved`() {
        assertNull(span(draft("2026-03-08", "02:30", "2026-03-08", "04:00", zone = NEW_YORK_ID)))
    }

    // --- endIsAfterStart ---

    @Test
    fun `endIsAfterStart is true for a normal event`() {
        assertTrue(endIsAfterStart(draft("2026-09-08", "09:00", "2026-09-08", "10:00")))
    }

    @Test
    fun `endIsAfterStart is false when the end matches the start`() {
        assertFalse(endIsAfterStart(draft("2026-09-08", "09:00", "2026-09-08", "09:00")))
    }

    @Test
    fun `endIsAfterStart is false when anything is missing`() {
        assertFalse(endIsAfterStart(draft("2026-09-08", "09:00", null, "10:00")))
    }

    private fun draft(
        startDate: String?,
        startTime: String?,
        endDate: String?,
        endTime: String?,
        zone: String = SAIGON_ID,
    ) = CalendarDraft(
        title = "Team planning",
        startDate = startDate,
        startTime = startTime,
        endDate = endDate,
        endTime = endTime,
        timeZone = zone,
    )

    private companion object {
        const val SAIGON_ID = "Asia/Ho_Chi_Minh"
        const val NEW_YORK_ID = "America/New_York"
        val SAIGON: TimeZone = TimeZone.of(SAIGON_ID)
        val NEW_YORK: TimeZone = TimeZone.of(NEW_YORK_ID)
        val NOW: LocalDateTime = LocalDateTime.parse("2026-09-05T14:30")
    }
}
