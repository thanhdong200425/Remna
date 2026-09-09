package com.dong.remna.core.data.analysis

import java.time.Clock
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Builds the `{now, timeZone, locale}` object that rides along with every screenshot.
 *
 * The model needs all three to resolve "tomorrow at 9" into a real date: the instant it is being
 * asked, the zone that instant should be read in, and the language the screenshot is written in.
 *
 * [Clock] is injected rather than read from [Instant.now] so a test can pin the answer, which is
 * the same reason `TimeModule` exists at all. The locale is read from the platform here — pinning
 * it would mean a second provider for a value no test asserts on.
 */
@Singleton
class AnalysisContextFactory
@Inject
constructor(private val clock: Clock) {

    fun create(): AnalysisContextDto = AnalysisContextDto(
        // Milliseconds and a `Z` suffix: byte-for-byte what `new Date().toISOString()` produces in
        // the Expo app, so the backend's `z.iso.datetime({ offset: true })` sees exactly the input
        // it has been accepting all along. Nanosecond precision would also parse, but matching the
        // shipping client is worth more than the extra digits.
        now = DateTimeFormatter.ISO_INSTANT.format(Instant.now(clock).truncatedTo(ChronoUnit.MILLIS)),
        timeZone = clock.zone.id,
        locale = Locale.getDefault().toLanguageTag(),
    )
}
