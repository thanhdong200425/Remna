package com.dong.remna.core.common

import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toJavaLocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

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

    /** "Tue, Sep 8", or null when the stored value is not a real date. */
    fun date(value: String?, locale: Locale = Locale.getDefault()): String? {
        val parsed = parseIsoDate(value) ?: return null
        return DATE_PATTERN.withLocale(locale).format(parsed.toJavaLocalDate())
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
     * A fixed skeleton rather than `ofLocalizedDate(MEDIUM)`, because Expo asks for weekday + short
     * month + numeric day and no localized style includes exactly that set. `ofPattern` still
     * translates the names through the locale, so "Tue, Sep 8" becomes the right words elsewhere.
     */
    private val DATE_PATTERN: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, MMM d")
    private val TIME_PATTERN: DateTimeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
}
