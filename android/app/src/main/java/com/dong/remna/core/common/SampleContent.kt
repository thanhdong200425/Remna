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
 *
 * When the app is Vietnamese, the event sample is the chat in [SampleChat] instead of the poster.
 * The word sample stays this English article: the AI writes the definition in Vietnamese.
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

    /** The poster is always English. The Vietnamese event sample is [SampleChat]. */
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

/**
 * The text of the Vietnamese event sample: a chat screenshot where a friend sets a coffee date.
 *
 * All of it is made up: the title, the contact, the café and the street. The screen copies no real
 * chat app. The date is the same Saturday as the English poster ([SampleContent.eventDate]).
 */
object SampleChat {
    /** A plain title, not the name of a real app. */
    const val TITLE = "Tin nhắn"
    const val CONTACT = "Linh"
    const val DAY_LABEL = "Hôm nay"
    const val INPUT_HINT = "Nhập tin nhắn"
    const val PLACE = "Quán Mây, 12 Hoa Sữa"

    /** The event the signed-out demo shows for this chat. The chat itself has no title. */
    const val EVENT_TITLE = "Cà phê với Linh"

    /** "3 giờ chiều" in the chat, written as a clock time. */
    const val EVENT_TIME = "15:00"

    /** One message. [fromMe] is the user's own message, on the right. */
    data class Bubble(val fromMe: Boolean, val text: String)

    /** "Thứ Bảy, 3/10". The event is always on a Saturday. */
    fun eventDateLabel(today: LocalDate): String = "Thứ Bảy, " + DAY_MONTH_FORMAT.format(SampleContent.eventDate(today))

    /** The messages, from top to bottom. */
    fun messages(today: LocalDate): List<Bubble> = listOf(
        Bubble(fromMe = false, text = "${eventDateLabel(today)} bạn rảnh không? Đi cà phê với mình nha!"),
        Bubble(fromMe = true, text = "Rảnh nè. Mấy giờ vậy?"),
        Bubble(fromMe = false, text = "3 giờ chiều nhé, ở $PLACE."),
        Bubble(fromMe = true, text = "Ok, hẹn gặp bạn ở đó!"),
    )

    /** Day and month with no leading zero, as Vietnamese people write them: "3/10". */
    private val DAY_MONTH_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("d/M", Locale.ROOT)
}
