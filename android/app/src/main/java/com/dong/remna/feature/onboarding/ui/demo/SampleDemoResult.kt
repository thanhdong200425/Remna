package com.dong.remna.feature.onboarding.ui.demo

import com.dong.remna.core.common.SampleChat
import com.dong.remna.core.common.SampleContent
import com.dong.remna.core.domain.analysis.SampleKind
import com.dong.remna.core.domain.language.AppLanguage
import java.time.LocalDate

/**
 * What the signed-out demo shows after it "reads" a sample.
 *
 * Written by hand: no AI call and no network, because a signed-out user has no access token. The
 * screen labels it "Example", so the user knows that the AI did not read it.
 */
sealed interface SampleDemoResult {
    data class Event(val title: String, val date: String, val time: String, val place: String) : SampleDemoResult

    /** The meaning is a string resource, so it follows the app language like a real AI result. */
    data class Word(val word: String, val sentence: String) : SampleDemoResult
}

/**
 * The result for [kind], taken from the same values that draw the sample picture
 * ([SampleContent] and [SampleChat]). So the picture and the result can never differ.
 *
 * When the app is Vietnamese, the event sample is the chat, not the English poster
 * (see `AndroidSampleScreenshots`). The word sample is the English article in both languages.
 */
fun sampleDemoResult(kind: SampleKind, today: LocalDate, language: AppLanguage): SampleDemoResult = when (kind) {
    SampleKind.Event -> if (language == AppLanguage.Vietnamese) {
        SampleDemoResult.Event(
            title = SampleChat.EVENT_TITLE,
            date = SampleChat.eventDateLabel(today),
            time = SampleChat.EVENT_TIME,
            place = SampleChat.PLACE,
        )
    } else {
        SampleDemoResult.Event(
            title = SampleContent.EVENT_TITLE_LINES.joinToString(" "),
            date = SampleContent.eventDateLabel(today),
            time = SampleContent.EVENT_TIME,
            place = SampleContent.EVENT_PLACE,
        )
    }

    SampleKind.Word -> SampleDemoResult.Word(
        word = SampleContent.ARTICLE_HIGHLIGHT,
        sentence = SampleContent.ARTICLE_PARAGRAPHS.first { SampleContent.ARTICLE_HIGHLIGHT in it },
    )
}
