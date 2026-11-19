package com.dong.remna.core.data.onboarding

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.core.graphics.createBitmap
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.Dispatcher
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.common.RemnaDispatcher
import com.dong.remna.core.common.SampleChat
import com.dong.remna.core.common.SampleContent
import com.dong.remna.core.domain.analysis.SampleKind
import com.dong.remna.core.domain.analysis.ScreenshotMimeType
import com.dong.remna.core.domain.analysis.ScreenshotSource
import com.dong.remna.core.domain.language.AppLanguage
import com.dong.remna.core.domain.language.AppLanguageRepository
import com.dong.remna.core.domain.onboarding.SampleScreenshots
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Draws the two sample screenshots with `android.graphics` and writes them as PNG into cache.
 *
 * Drawn at run time, not shipped as image files, because the event poster must carry a date in the
 * near future (see [SampleContent.eventDate]). The word sample is drawn the same way so both look
 * alike. The size is a phone screenshot's, 1080 × 1920, far under the backend's 25-megapixel limit.
 *
 * The file is a source, like a Share Sheet `content://`: intake copies it into its own cache
 * folder, so this file can be overwritten by the next sample without touching a flow.
 *
 * When the app is Vietnamese, the event sample is a Vietnamese chat ([SampleChat]) and not the
 * English poster. The file name carries the language, so a change of language never reuses the
 * picture of the other one.
 */
@Singleton
class AndroidSampleScreenshots
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val clock: Clock,
    private val languages: AppLanguageRepository,
    @param:Dispatcher(RemnaDispatcher.IO) private val ioDispatcher: CoroutineDispatcher,
) : SampleScreenshots {

    override suspend fun create(kind: SampleKind): AppResult<ScreenshotSource> = withContext(ioDispatcher) {
        try {
            // Read once, so the picture and the file name always agree.
            val language = languages.current()
            val bitmap = createBitmap(WIDTH, HEIGHT)
            val canvas = Canvas(bitmap)
            when (kind) {
                SampleKind.Event -> if (language == AppLanguage.Vietnamese) {
                    drawChat(canvas, LocalDate.now(clock))
                } else {
                    drawEventPoster(canvas, LocalDate.now(clock))
                }

                SampleKind.Word -> drawArticle(canvas)
            }
            val directory = File(context.cacheDir, SAMPLE_DIRECTORY).apply { mkdirs() }
            val file = File(directory, "${kind.name.lowercase()}-${language.tag}.png")
            file.outputStream().use { output -> bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, output) }
            bitmap.recycle()
            AppResult.Success(
                ScreenshotSource(
                    uri = Uri.fromFile(file).toString(),
                    declaredMimeType = ScreenshotMimeType.Png.wireValue,
                    sample = kind,
                ),
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            AppResult.Failure(DomainError.Unknown(error))
        }
    }

    /**
     * A dark event poster, full screen, like a screenshot of an invitation. The brand colors and
     * the two circles in the corner are the ones in the approved onboarding drawing.
     */
    private fun drawEventPoster(canvas: Canvas, today: LocalDate) {
        canvas.drawColor(POSTER_BACKGROUND)
        val shape = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawCircle(918f, 162f, 306f, shape.apply { color = POSTER_SHAPE })
        canvas.drawCircle(860f, 205f, 76f, shape.apply { color = POSTER_ACCENT })
        val left = MARGIN.toFloat()
        val maxWidth = (WIDTH - 2 * MARGIN).toFloat()

        val eyebrow = paint(size = 44f, color = POSTER_ACCENT, bold = true).apply { letterSpacing = 0.2f }
        canvas.drawText(SampleContent.EVENT_EYEBROW, left, 400f, eyebrow)

        val title = paint(size = 128f, color = POSTER_TEXT, bold = true)
        SampleContent.EVENT_TITLE_LINES.forEachIndexed { index, line ->
            canvas.drawText(line, left, 580f + index * 150f, title.fitting(line, maxWidth))
        }

        val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = POSTER_ACCENT }
        canvas.drawRoundRect(RectF(left, 800f, left + 180f, 814f), 7f, 7f, accent)

        val info = paint(size = 60f, color = POSTER_TEXT, bold = true)
        val dateLabel = SampleContent.eventDateLabel(today)
        canvas.drawText(dateLabel, left, 960f, info.fitting(dateLabel, maxWidth))
        canvas.drawText(SampleContent.EVENT_TIME, left, 1050f, info.fitting(SampleContent.EVENT_TIME, maxWidth))

        val detail = paint(size = 50f, color = POSTER_SOFT)
        canvas.drawText(SampleContent.EVENT_PLACE, left, 1200f, detail.fitting(SampleContent.EVENT_PLACE, maxWidth))
        canvas.drawText(SampleContent.EVENT_DETAILS, left, 1280f, detail.fitting(SampleContent.EVENT_DETAILS, maxWidth))

        val footer = paint(size = 42f, color = POSTER_ACCENT, bold = true)
        canvas.drawText(SampleContent.EVENT_FOOTER, left, 1720f, footer.fitting(SampleContent.EVENT_FOOTER, maxWidth))
    }

    /**
     * A light chat screen in Vietnamese, like a screenshot of a chat with a friend: a plain header
     * with the contact, four messages, and an empty input bar.
     *
     * It uses the colors of the app and copies no real chat app. The friend's messages are white
     * on the left, the user's own messages are cobalt on the right.
     */
    private fun drawChat(canvas: Canvas, today: LocalDate) {
        canvas.drawColor(CHAT_BACKGROUND)
        val left = MARGIN.toFloat()
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)

        // The header: the plain title, then the contact with a round letter.
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), CHAT_HEADER_BOTTOM, fill.apply { color = ARTICLE_BACKGROUND })
        val title = paint(size = 38f, color = ARTICLE_MUTED, bold = true)
        canvas.drawText(SampleChat.TITLE, left, 150f, title)
        canvas.drawCircle(left + 56f, 250f, 56f, fill.apply { color = POSTER_SHAPE })
        val letter = paint(size = 56f, color = POSTER_TEXT, bold = true).apply { textAlign = Paint.Align.CENTER }
        canvas.drawText(SampleChat.CONTACT.take(1), left + 56f, 270f, letter)
        canvas.drawText(SampleChat.CONTACT, left + 140f, 272f, paint(size = 58f, color = ARTICLE_HEADING, bold = true))
        canvas.drawRect(
            0f,
            CHAT_HEADER_BOTTOM - 2f,
            WIDTH.toFloat(),
            CHAT_HEADER_BOTTOM,
            fill.apply {
                color = CHAT_LINE
            },
        )

        val day = paint(size = 36f, color = ARTICLE_MUTED, bold = true).apply { textAlign = Paint.Align.CENTER }
        canvas.drawText(SampleChat.DAY_LABEL, WIDTH / 2f, CHAT_HEADER_BOTTOM + 110f, day)

        var top = CHAT_HEADER_BOTTOM + 180f
        SampleChat.messages(today).forEach { bubble ->
            top = drawBubble(canvas, bubble, top) + BUBBLE_GAP
        }

        // The input bar, empty, at the bottom.
        canvas.drawRect(0f, HEIGHT - 200f, WIDTH.toFloat(), HEIGHT.toFloat(), fill.apply { color = ARTICLE_BACKGROUND })
        canvas.drawRoundRect(
            RectF(left - 40f, HEIGHT - 160f, WIDTH - left + 40f, HEIGHT - 60f),
            50f,
            50f,
            fill.apply { color = CHAT_BACKGROUND },
        )
        canvas.drawText(SampleChat.INPUT_HINT, left + 10f, HEIGHT - 95f, paint(size = 42f, color = ARTICLE_MUTED))
    }

    /** Draws one message from [top] and returns the bottom of its bubble. */
    private fun drawBubble(canvas: Canvas, bubble: SampleChat.Bubble, top: Float): Float {
        val text = paint(size = 50f, color = if (bubble.fromMe) POSTER_TEXT else ARTICLE_HEADING)
        val lines = wrap(bubble.text, text, BUBBLE_MAX_TEXT_WIDTH)
        val textWidth = lines.maxOf { text.measureText(it) }
        val width = textWidth + 2 * BUBBLE_PADDING_X
        val height = lines.size * BUBBLE_LINE_HEIGHT + 2 * BUBBLE_PADDING_Y - (BUBBLE_LINE_HEIGHT - 50f)
        val bubbleLeft = if (bubble.fromMe) WIDTH - CHAT_SIDE - width else CHAT_SIDE
        val rect = RectF(bubbleLeft, top, bubbleLeft + width, top + height)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (bubble.fromMe) POSTER_SHAPE else ARTICLE_BACKGROUND
        }
        canvas.drawRoundRect(rect, BUBBLE_RADIUS, BUBBLE_RADIUS, fill)
        lines.forEachIndexed { index, line ->
            // 50 px text: the baseline is about 40 px under the top of the line.
            val baseline = top + BUBBLE_PADDING_Y + 40f + index * BUBBLE_LINE_HEIGHT
            canvas.drawText(line, bubbleLeft + BUBBLE_PADDING_X, baseline, text)
        }
        return rect.bottom
    }

    /** A light article page with one word highlighted, like a screenshot from a reading app. */
    private fun drawArticle(canvas: Canvas) {
        canvas.drawColor(ARTICLE_BACKGROUND)
        val left = MARGIN.toFloat()
        val maxWidth = (WIDTH - 2 * MARGIN).toFloat()

        val label = paint(size = 38f, color = ARTICLE_MUTED, bold = true).apply { letterSpacing = 0.2f }
        canvas.drawText(SampleContent.ARTICLE_LABEL, left, 300f, label)

        val headline = paint(size = 80f, color = ARTICLE_HEADING, bold = true)
        var y = 420f
        wrap(SampleContent.ARTICLE_HEADLINE, headline, maxWidth).forEach { line ->
            canvas.drawText(line, left, y, headline)
            y += 100f
        }

        val byline = paint(size = 40f, color = ARTICLE_MUTED)
        canvas.drawText(SampleContent.ARTICLE_BYLINE, left, y + 10f, byline)
        y += 150f

        val body = paint(size = 54f, color = ARTICLE_BODY)
        val highlight = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ARTICLE_HIGHLIGHT }
        SampleContent.ARTICLE_PARAGRAPHS.forEach { paragraph ->
            wrap(paragraph, body, maxWidth).forEach { line ->
                drawLineWithHighlight(canvas, line, left, y, body, highlight)
                y += 84f
            }
            y += 48f
        }
    }

    /** Draws [line] word by word, with a marker behind the one word the sample is about. */
    private fun drawLineWithHighlight(
        canvas: Canvas,
        line: String,
        left: Float,
        baseline: Float,
        text: Paint,
        marker: Paint,
    ) {
        var x = left
        val space = text.measureText(" ")
        line.split(' ').forEach { word ->
            val width = text.measureText(word)
            if (word.trim { !it.isLetter() }.equals(SampleContent.ARTICLE_HIGHLIGHT, ignoreCase = true)) {
                canvas.drawRoundRect(RectF(x - 8f, baseline - 52f, x + width + 8f, baseline + 16f), 10f, 10f, marker)
            }
            canvas.drawText(word, x, baseline, text)
            x += width + space
        }
    }

    /** Greedy word wrap. Enough for the fixed text drawn here: Vietnamese also puts spaces between words. */
    private fun wrap(text: String, paint: Paint, maxWidth: Float): List<String> {
        val lines = mutableListOf<String>()
        var current = ""
        text.split(' ').forEach { word ->
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (current.isNotEmpty() && paint.measureText(candidate) > maxWidth) {
                lines += current
                current = word
            } else {
                current = candidate
            }
        }
        if (current.isNotEmpty()) lines += current
        return lines
    }

    private fun paint(size: Float, color: Int, bold: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    /** A copy of this paint, made smaller when [text] would not fit in [maxWidth]. Long month names need it. */
    private fun Paint.fitting(text: String, maxWidth: Float): Paint {
        val width = measureText(text)
        if (width <= maxWidth) return this
        return Paint(this).apply { textSize = this@fitting.textSize * maxWidth / width }
    }

    private companion object {
        const val WIDTH = 1080
        const val HEIGHT = 1920
        const val MARGIN = 96
        const val PNG_QUALITY = 100
        const val SAMPLE_DIRECTORY = "samples"

        // The poster uses the brand colors in res/values/colors.xml: ink, cobalt and lime. They
        // are written again here because this class draws with android.graphics, not Compose.
        const val POSTER_BACKGROUND = 0xFF0B1340.toInt()
        const val POSTER_SHAPE = 0xFF2B4BFF.toInt()
        const val POSTER_TEXT = 0xFFFFFFFF.toInt()
        const val POSTER_SOFT = 0xFFDCE2FF.toInt()
        const val POSTER_ACCENT = 0xFFC8F23A.toInt()

        // The article uses RemnaColors: Card, Heading, Body, Muted and WarningSoft.
        const val ARTICLE_BACKGROUND = 0xFFFFFFFF.toInt()
        const val ARTICLE_HEADING = 0xFF141A26.toInt()
        const val ARTICLE_BODY = 0xFF384152.toInt()
        const val ARTICLE_MUTED = 0xFF5A6474.toInt()
        const val ARTICLE_HIGHLIGHT = 0xFFFFF0C2.toInt()

        // The chat uses RemnaColors.Background and Divider, with the cobalt of the poster and the
        // white, heading and muted colors of the article.
        const val CHAT_BACKGROUND = 0xFFF3F5F8.toInt()
        const val CHAT_LINE = 0xFFEAEEF3.toInt()
        const val CHAT_HEADER_BOTTOM = 340f
        const val CHAT_SIDE = 64f
        const val BUBBLE_MAX_TEXT_WIDTH = 640f
        const val BUBBLE_PADDING_X = 40f
        const val BUBBLE_PADDING_Y = 30f
        const val BUBBLE_LINE_HEIGHT = 68f
        const val BUBBLE_RADIUS = 44f
        const val BUBBLE_GAP = 36f
    }
}
