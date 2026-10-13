package com.dong.remna.core.ui

import android.graphics.BlurMaskFilter
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import com.dong.remna.R
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaTheme

/**
 * The kinds of thing Remnas makes from a screenshot. Each one has a drawing, a "sticker".
 *
 * The sign-in picture shows six of them, the ones from its drawing. The onboarding intro shows all
 * seven, including the reminder. The sample picker uses the ones that have a sample.
 */
enum class KindSticker { Event, Word, Place, Contact, Task, Reminder, Note }

/**
 * One sticker, as wide as its modifier says. It keeps the ratio of its own drawing.
 *
 * It is decoration, so it is hidden from accessibility services. Put the name of the kind in a
 * text next to it.
 *
 * @param shadow the soft shadow under the sticker. Turn it off at small sizes, where it looks like
 *   a dirty edge.
 */
@Composable
fun KindStickerImage(kind: KindSticker, modifier: Modifier = Modifier, shadow: Boolean = true) {
    val art = rememberKindStickerArt()
    val box = art.boxOf(kind)
    Canvas(modifier = modifier.aspectRatio(box.width / box.height).clearAndSetSemantics {}) {
        with(art) { placeSticker(kind, left = 0f, top = 0f, width = size.width, shadow = shadow) }
    }
}

/** One sticker that fits in a square of [size]: its longer side is [size]. */
@Composable
fun KindStickerImage(kind: KindSticker, size: Dp, modifier: Modifier = Modifier, shadow: Boolean = true) {
    val box = rememberKindStickerArt().boxOf(kind)
    KindStickerImage(
        kind = kind,
        modifier = modifier.width(size * (box.width / maxOf(box.width, box.height))),
        shadow = shadow,
    )
}

/** The drawings, built once for the current density. */
@Composable
fun rememberKindStickerArt(): KindStickerArt {
    val ink = colorResource(R.color.brand_ink)
    val lime = colorResource(R.color.brand_lime)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(ink, lime, measurer, density) {
        KindStickerArt(
            ink = ink,
            lime = lime,
            date = measurer.measureSticker(CALENDAR_DATE, CALENDAR_DATE_SIZE, density),
            letters = measurer.measureSticker(FLASHCARD_LETTERS, FLASHCARD_LETTERS_SIZE, density),
        )
    }
}

/**
 * The stickers and the small sparkle mark.
 *
 * Each sticker has its own small canvas, its "box" ([boxOf]). All numbers in a drawing are in that
 * box. [placeSticker] places, turns and scales the box. The paths are built once here, not on
 * every frame.
 */
class KindStickerArt(
    private val ink: Color,
    private val lime: Color,
    private val date: TextLayoutResult,
    private val letters: TextLayoutResult,
) {
    private val soft = RemnaColors.Outline

    private val shadowPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = ink.copy(alpha = SHADOW_ALPHA).toArgb()
        maskFilter = BlurMaskFilter(SHADOW_BLUR, BlurMaskFilter.Blur.NORMAL)
    }

    private val calendarBody = roundRectPath(left = 4f, top = 10f, width = 112f, height = 106f, radius = 22f)
    private val calendarBand = Path().apply {
        val corner = CornerRadius(22f)
        addRoundRect(
            RoundRect(
                left = 4f,
                top = 10f,
                right = 116f,
                bottom = 46f,
                topLeftCornerRadius = corner,
                topRightCornerRadius = corner,
            ),
        )
    }
    private val pin = Path().apply {
        moveTo(48f, 4f)
        cubicTo(24f, 4f, 6f, 22f, 6f, 45f)
        cubicTo(6f, 75f, 40f, 111f, 48f, 120f)
        cubicTo(56f, 111f, 90f, 75f, 90f, 45f)
        cubicTo(90f, 22f, 72f, 4f, 48f, 4f)
        close()
    }
    private val flashcard = roundRectPath(left = 3f, top = 3f, width = 144f, height = 98f, radius = 20f)
    private val face = Path().apply { addOval(Rect(center = Offset(60f, 60f), radius = 57f)) }
    private val taskCard = roundRectPath(left = 3f, top = 3f, width = 124f, height = 124f, radius = 24f)
    private val check = Path().apply {
        moveTo(26f, 32f)
        lineTo(31f, 37f)
        lineTo(39f, 27f)
    }
    private val bell = Path().apply {
        moveTo(28f, 86f)
        cubicTo(28f, 50f, 40f, 30f, 60f, 30f)
        cubicTo(80f, 30f, 92f, 50f, 92f, 86f)
        lineTo(104f, 100f)
        lineTo(16f, 100f)
        close()
    }
    private val noteSheet = Path().apply {
        moveTo(22f, 3f)
        lineTo(72f, 3f)
        lineTo(107f, 38f)
        lineTo(107f, 108f)
        arcTo(Rect(69f, 89f, 107f, 127f), startAngleDegrees = 0f, sweepAngleDegrees = 90f, forceMoveTo = false)
        lineTo(22f, 127f)
        arcTo(Rect(3f, 89f, 41f, 127f), startAngleDegrees = 90f, sweepAngleDegrees = 90f, forceMoveTo = false)
        lineTo(3f, 22f)
        arcTo(Rect(3f, 3f, 41f, 41f), startAngleDegrees = 180f, sweepAngleDegrees = 90f, forceMoveTo = false)
        close()
    }
    private val noteFold = Path().apply {
        moveTo(72f, 3f)
        lineTo(72f, 23f)
        arcTo(Rect(72f, 8f, 102f, 38f), startAngleDegrees = 180f, sweepAngleDegrees = -90f, forceMoveTo = false)
        lineTo(107f, 38f)
        close()
    }
    private val sparkle = Path().apply {
        moveTo(6f, 0f)
        quadraticTo(7f, 5f, 12f, 6f)
        quadraticTo(7f, 7f, 6f, 12f)
        quadraticTo(5f, 7f, 0f, 6f)
        quadraticTo(5f, 5f, 6f, 0f)
        close()
    }

    /** The size of the sticker's own canvas. */
    fun boxOf(kind: KindSticker): Size = when (kind) {
        KindSticker.Event -> Size(120f, 120f)
        KindSticker.Word -> Size(150f, 104f)
        KindSticker.Place -> Size(96f, 124f)
        KindSticker.Contact -> Size(120f, 120f)
        KindSticker.Task -> Size(130f, 130f)
        KindSticker.Reminder -> Size(120f, 128f)
        KindSticker.Note -> Size(110f, 130f)
    }

    /** The shape of the sticker, used for the shadow under it. */
    private fun outlineOf(kind: KindSticker): Path = when (kind) {
        KindSticker.Event -> calendarBody
        KindSticker.Word -> flashcard
        KindSticker.Place -> pin
        KindSticker.Contact -> face
        KindSticker.Task -> taskCard
        KindSticker.Reminder -> bell
        KindSticker.Note -> noteSheet
    }

    /**
     * Draws one sticker. Its box is placed at [left], [top] with the given [width], and turned by
     * [degrees] around its centre.
     *
     * [shadowDrop] is how far the shadow is under the sticker, in the units of the caller.
     */
    fun DrawScope.placeSticker(
        kind: KindSticker,
        left: Float,
        top: Float,
        width: Float,
        degrees: Float = 0f,
        shadow: Boolean = true,
        shadowDrop: Float = width * SHADOW_DROP_RATIO,
    ) {
        val box = boxOf(kind)
        val boxScale = width / box.width
        withTransform({
            translate(left, top)
            rotate(degrees, pivot = Offset(width / 2f, box.height * boxScale / 2f))
            scale(boxScale, boxScale, pivot = Offset.Zero)
        }) {
            if (shadow) {
                drawIntoCanvas { canvas ->
                    canvas.save()
                    canvas.translate(0f, shadowDrop / boxScale)
                    canvas.nativeCanvas.drawPath(outlineOf(kind).asAndroidPath(), shadowPaint)
                    canvas.restore()
                }
            }
            when (kind) {
                KindSticker.Event -> drawCalendar()
                KindSticker.Word -> drawFlashcard()
                KindSticker.Place -> drawPin()
                KindSticker.Contact -> drawContact()
                KindSticker.Task -> drawTasks()
                KindSticker.Reminder -> drawReminder()
                KindSticker.Note -> drawNote()
            }
        }
    }

    /** The four-point sparkle, in a square of [size] at [left], [top]. */
    fun DrawScope.drawSparkle(left: Float, top: Float, size: Float, color: Color) {
        withTransform({
            translate(left, top)
            scale(size / SPARKLE_BOX, size / SPARKLE_BOX, pivot = Offset.Zero)
        }) {
            drawPath(sparkle, color)
        }
    }

    /**
     * Event: a calendar page with a date.
     *
     * The header is ink and not lime, because on the sign-in picture the status bar clock is on
     * top of it and the clock is white.
     */
    private fun DrawScope.drawCalendar() {
        drawPath(calendarBody, Color.White)
        drawPath(calendarBand, ink)
        drawRoundRect(lime, topLeft = Offset(32f, 2f), size = Size(10f, 22f), cornerRadius = CornerRadius(5f))
        drawRoundRect(lime, topLeft = Offset(78f, 2f), size = Size(10f, 22f), cornerRadius = CornerRadius(5f))
        drawText(date, color = ink, topLeft = Offset(60f - date.size.width / 2f, 98f - date.firstBaseline))
    }

    /** Place: a map pin. */
    private fun DrawScope.drawPin() {
        drawPath(pin, lime)
        drawCircle(ink, radius = 16f, center = Offset(48f, 45f))
    }

    /** Word: a flashcard. */
    private fun DrawScope.drawFlashcard() {
        drawPath(flashcard, Color.White)
        drawText(letters, color = ink, topLeft = Offset(22f, 60f - letters.firstBaseline))
        bar(soft, left = 22f, top = 74f, width = 62f, height = 8f)
        drawCircle(lime, radius = 10f, center = Offset(112f, 32f))
    }

    /** Contact: a round profile picture. */
    private fun DrawScope.drawContact() {
        drawPath(face, Color.White)
        drawCircle(ink, radius = 19f, center = Offset(60f, 46f))
        // The shoulders are an oval that continues below the circle, so the circle cuts it.
        clipPath(face) {
            drawOval(ink, topLeft = Offset(22f, 78f), size = Size(76f, 64f))
        }
    }

    /** Task: a list with the first row checked. */
    private fun DrawScope.drawTasks() {
        val boxStroke = Stroke(width = 3f)
        drawPath(taskCard, Color.White)
        drawRoundRect(lime, topLeft = Offset(20f, 20f), size = Size(24f, 24f), cornerRadius = CornerRadius(8f))
        drawPath(check, ink, style = Stroke(width = 3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        bar(ink, left = 54f, top = 27f, width = 54f, height = 9f)
        drawRoundRect(soft, Offset(21.5f, 55.5f), Size(21f, 21f), CornerRadius(7f), style = boxStroke)
        bar(soft, left = 54f, top = 61f, width = 42f, height = 9f)
        drawRoundRect(soft, Offset(21.5f, 89.5f), Size(21f, 21f), CornerRadius(7f), style = boxStroke)
        bar(soft, left = 54f, top = 95f, width = 50f, height = 9f)
    }

    /** Reminder: a bell, with a lime hanger and an ink clapper. */
    private fun DrawScope.drawReminder() {
        drawCircle(lime, radius = 8f, center = Offset(60f, 22f))
        drawPath(bell, Color.White)
        drawCircle(ink, radius = 9f, center = Offset(60f, 114f))
    }

    /** Note: a sheet with a folded corner and a lime tag. */
    private fun DrawScope.drawNote() {
        drawPath(noteSheet, Color.White)
        drawPath(noteFold, soft)
        bar(ink, left = 20f, top = 52f, width = 56f, height = 8f)
        bar(soft, left = 20f, top = 70f, width = 70f, height = 8f)
        bar(soft, left = 20f, top = 88f, width = 46f, height = 8f)
        bar(lime, left = 20f, top = 104f, width = 50f, height = 13f)
    }

    /** A bar with fully round ends: a line of text in a picture. */
    private fun DrawScope.bar(color: Color, left: Float, top: Float, width: Float, height: Float) {
        drawRoundRect(color, Offset(left, top), Size(width, height), CornerRadius(height / 2f))
    }
}

private fun roundRectPath(left: Float, top: Float, width: Float, height: Float, radius: Float) = Path().apply {
    addRoundRect(RoundRect(left, top, left + width, top + height, CornerRadius(radius)))
}

/**
 * Measures the text on a sticker. [size] is in the units of the sticker's box, not sp: the canvas
 * scale makes it the right size on screen, and the user's font size setting must not change a
 * picture.
 */
private fun TextMeasurer.measureSticker(text: String, size: Float, density: Density): TextLayoutResult {
    val noFontScale = Density(density = density.density, fontScale = 1f)
    return measure(
        text = text,
        style = TextStyle(
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.ExtraBold,
            fontSize = with(noFontScale) { size.toSp() },
        ),
        density = noFontScale,
    )
}

// The text on the calendar and the flashcard. It is part of the picture and is not translated.
private const val CALENDAR_DATE = "14"
private const val CALENDAR_DATE_SIZE = 46f
private const val FLASHCARD_LETTERS = "Aa"
private const val FLASHCARD_LETTERS_SIZE = 44f

private const val SPARKLE_BOX = 12f

// The shadow under each sticker. Android 8 (API 26 and 27) does not blur it, so it is a plain
// darker shape there.
private const val SHADOW_ALPHA = 0.28f
private const val SHADOW_BLUR = 14f
private const val SHADOW_DROP_RATIO = 0.08f

@Preview(showBackground = true, backgroundColor = 0xFF2B4BFF, widthDp = 120)
@Composable
private fun KindStickerImagePreview() {
    RemnaTheme { KindStickerImage(KindSticker.Task) }
}
