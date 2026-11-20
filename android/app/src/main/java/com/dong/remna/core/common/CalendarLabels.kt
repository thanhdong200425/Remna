@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.common

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toJavaLocalDateTime
import kotlinx.datetime.toJavaLocalTime
import kotlinx.datetime.toJavaZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.TemporalAccessor
import java.util.Locale
import kotlin.time.ExperimentalTime
import kotlin.time.Instant
import kotlin.time.toJavaInstant

/**
 * The one place in the date and time code that is allowed to use `java.time`.
 *
 * kotlinx-datetime is the project standard for date and time *logic*, and it has no locale support
 * at all — no month names, no weekday names, no notion of whether this user reads 9:00 AM or 09:00.
 * Only the platform formatter knows that, and it reads the user's own regional settings.
 *
 * Keeping the seam in its own file is the point: [CalendarDateTime] stays free of platform types and
 * trivially unit-testable, and anyone wondering why two date libraries are in play finds the answer
 * here rather than guessing.
 *
 * The label shapes are Expo's, from `Intl.DateTimeFormat`:
 * - date → `weekday: "short", month: "short", day: "numeric"` → "Tue, Sep 8"
 * - time → `hour: "numeric", minute: "2-digit"` → "9:00 AM" or "09:00", by locale
 */
object CalendarLabels {

    /** "Tue, Sep 8" ("Th 3, 8 thg 9" in Vietnamese), or null when the stored value is not a real date. */
    fun date(value: String?, locale: Locale = Locale.getDefault()): String? {
        val parsed = parseIsoDate(value) ?: return null
        val pattern = if (locale.isVietnamese()) DATE_PATTERN_VI else DATE_PATTERN
        return pattern.withLocale(locale).format(parsed.toJavaLocalDate())
    }

    /**
     * "9:00 AM" or "09:00" — which one is the user's setting, not ours.
     *
     * `SHORT` is the localized time style, which is what makes the 12-hour and 24-hour split follow
     * the device instead of being hard-coded.
     */
    fun time(value: String?, locale: Locale = Locale.getDefault()): String? {
        val parsed = parseClockTime(value) ?: return null
        return TIME_PATTERN.withLocale(locale).format(parsed.toJavaLocalTime())
    }

    /**
     * "Sep 8, 2026, 9:00 AM" — a saved event's subtitle in the library list.
     *
     * Rendered in the event's **own** timezone, not the phone's, which is what Expo's
     * `timeZone: saved.item.timeZone` does. An event saved for a meeting in another country reads
     * as the time that meeting starts there, not as the time it would be here.
     */
    fun instantMedium(instant: Instant, zone: TimeZone, locale: Locale = Locale.getDefault()): String =
        if (locale.isVietnamese()) {
            dateThenTime(MEDIUM_DATE, instant.atZone(zone), locale)
        } else {
            MEDIUM_DATE_TIME.withLocale(locale).format(instant.atZone(zone))
        }

    /** "Tuesday, September 8, 2026 at 9:00 AM" — the same moment on the detail screen. */
    fun instantFull(instant: Instant, zone: TimeZone, locale: Locale = Locale.getDefault()): String =
        if (locale.isVietnamese()) {
            dateThenTime(FULL_DATE, instant.atZone(zone), locale)
        } else {
            FULL_DATE_TIME.withLocale(locale).format(instant.atZone(zone))
        }

    /** "September 8, 2026" — the "Saved …" line on a vocabulary item, in the phone's own zone. */
    fun dateLong(instant: Instant, zone: TimeZone, locale: Locale = Locale.getDefault()): String =
        LONG_DATE.withLocale(locale).format(instant.atZone(zone))

    /**
     * "Sep 8, 2026" — the due date of a task. A wall-clock day, so no zone is involved: it is the
     * same day wherever the phone is.
     */
    fun localDate(date: LocalDate, locale: Locale = Locale.getDefault()): String =
        MEDIUM_DATE.withLocale(locale).format(date.toJavaLocalDate())

    /** "Sep 8, 2026, 9:00 AM" — the wall-clock moment of a task or a reminder, in its own zone. */
    fun localDateTime(date: LocalDate, time: LocalTime, locale: Locale = Locale.getDefault()): String {
        val moment = LocalDateTime(date, time).toJavaLocalDateTime()
        return if (locale.isVietnamese()) {
            dateThenTime(MEDIUM_DATE, moment, locale)
        } else {
            MEDIUM_DATE_TIME.withLocale(locale).format(moment)
        }
    }

    /** "9:00 AM" or "09:00" — the time alone, for a row whose day Home already names ("Today"). */
    fun localTime(time: LocalTime, locale: Locale = Locale.getDefault()): String =
        TIME_PATTERN.withLocale(locale).format(time.toJavaLocalTime())

    /**
     * "Monday, 07:00" or "Monday, 7:00 AM" — the weekday and the time of a moment in [zone]. The
     * Profile tab writes the start of the next scan week with it, in the zone of the phone.
     *
     * No date: the moment is always less than 7 days away, so the weekday names it.
     */
    fun weekdayAndTime(instant: Instant, zone: TimeZone, locale: Locale = Locale.getDefault()): String {
        val moment = instant.atZone(zone)
        return "${WEEKDAY_PATTERN.withLocale(locale).format(moment)}, ${TIME_PATTERN.withLocale(locale).format(moment)}"
    }

    private fun Instant.atZone(zone: TimeZone): ZonedDateTime = toJavaInstant().atZone(zone.toJavaZoneId())

    private fun Locale.isVietnamese(): Boolean = language == "vi"

    /**
     * "27 thg 11, 2026 lúc 17:00": the date first, then the time.
     *
     * The localized date-time styles of Java put the time first in Vietnamese ("17:00 27 thg 11,
     * 2026"). That reads badly next to "Hôm nay · 18:00" on Home, so Vietnamese joins the localized
     * date and the localized time itself. "lúc" ("at") is the word the full style of Java uses too.
     */
    private fun dateThenTime(dateStyle: DateTimeFormatter, moment: TemporalAccessor, locale: Locale): String =
        "${dateStyle.withLocale(locale).format(moment)} lúc ${TIME_PATTERN.withLocale(locale).format(moment)}"

    /**
     * A fixed skeleton rather than `ofLocalizedDate(MEDIUM)`, because Expo asks for weekday + short
     * month + numeric day and no localized style includes exactly that set. `ofPattern` still
     * translates the names through the locale, so "Tue, Sep 8" becomes the right words elsewhere.
     */
    private val DATE_PATTERN: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, MMM d")

    /** Vietnamese puts the day before the month: "Th 7, 28 thg 11", not "Th 7, thg 11 28". */
    private val DATE_PATTERN_VI: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, d MMM")
    private val TIME_PATTERN: DateTimeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
    private val WEEKDAY_PATTERN: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE")

    // These three are localized styles rather than patterns, because they match Expo's
    // `Intl.DateTimeFormat` options one for one: {medium, short}, {full, short} and {long}.
    private val MEDIUM_DATE_TIME: DateTimeFormatter =
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
    private val FULL_DATE_TIME: DateTimeFormatter =
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.FULL, FormatStyle.SHORT)
    private val LONG_DATE: DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)
    private val MEDIUM_DATE: DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
    private val FULL_DATE: DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)
}
