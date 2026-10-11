package com.dong.remna.core.common

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The text drawn on the two onboarding sample screenshots.
 *
 * All of it is made up. The event matches the landing page demo (`landing/src/landing-copy.ts`), so
 * the app and the marketing page show the same example.
 */
object SampleContent {
    const val EVENT_EYEBROW = "YOU'RE INVITED"
    val EVENT_TITLE_LINES = listOf("Northside", "Design Meetup")
    const val EVENT_TIME = "6:30 PM – 9:00 PM"
    const val EVENT_PLACE = "The Foundry, 44 Bridge St"
    const val EVENT_DETAILS = "Talks · Drinks · Portfolio night"
    const val EVENT_FOOTER = "Free entry · Everyone welcome"

    const val ARTICLE_LABEL = "READING"
    const val ARTICLE_HEADLINE = "The board pauses the new office plan"
    const val ARTICLE_BYLINE = "4 min read"
    val ARTICLE_PARAGRAPHS = listOf(
        "The design team showed its plan for a larger office on Monday.",
        "The proposal was met with considerable skepticism from the board.",
        "Several members asked for a clearer budget before the next vote.",
    )

    /** The word the article highlights, as a reader would before taking the screenshot. */
    const val ARTICLE_HIGHLIGHT = "skepticism"

    /** Always English: the poster is part of the image, and Remna is English-first. */
    private val EVENT_DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.US)

    /**
     * The Saturday of next week: at least [MIN_DAYS_AHEAD] days after [today], so between 6 and 12
     * days ahead.
     *
     * The sample is saved as a real calendar event, so its date must be in the future. The gap is
     * large enough that a sample saved late on a Friday night is still next week, not tomorrow.
     */
    fun eventDate(today: LocalDate): LocalDate {
        var date = today.plusDays(MIN_DAYS_AHEAD)
        while (date.dayOfWeek != DayOfWeek.SATURDAY) date = date.plusDays(1)
        return date
    }

    /** "Saturday, October 3, 2026". The year is on the poster, so the model does not have to guess it. */
    fun eventDateLabel(today: LocalDate): String = EVENT_DATE_FORMAT.format(eventDate(today))

    private const val MIN_DAYS_AHEAD = 6L
}
