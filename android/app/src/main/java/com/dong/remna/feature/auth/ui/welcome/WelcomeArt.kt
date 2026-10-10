package com.dong.remna.feature.auth.ui.welcome

import android.graphics.BlurMaskFilter
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.dong.remna.R
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaTheme

/**
 * The picture at the top of the sign-in screen: the wordmark on brand cobalt, with one object for
 * each kind of thing Remnas makes from a screenshot. The kinds are an event, a place, a word, a
 * contact, a task and a note.
 *
 * It is as wide as the screen and starts at the top edge, so the status bar is on top of it. The
 * edges cut the objects on purpose.
 *
 * It is decoration only, so it is hidden from accessibility services. Everything is drawn with
 * shapes, with no image file. The only resource is the wordmark vector.
 */
@Composable
internal fun WelcomeArt(modifier: Modifier = Modifier) {
    val ink = colorResource(R.color.brand_ink)
    val lime = colorResource(R.color.brand_lime)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val art = remember(ink, lime, measurer, density) {
        HeroArt(
            ink = ink,
            lime = lime,
            date = measurer.measureSticker(CALENDAR_DATE, CALENDAR_DATE_SIZE, density),
            letters = measurer.measureSticker(FLASHCARD_LETTERS, FLASHCARD_LETTERS_SIZE, density),
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth().clearAndSetSemantics {}) {
        // A narrow phone gets a shorter hero with the same proportions. A wide screen stops at
        // MaxHeight, so the hero does not take the whole screen on a tablet.
        val height = min(maxWidth * (DESIGN_HEIGHT / DESIGN_WIDTH), MaxHeight)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .clip(HeroShape)
                .background(colorResource(R.color.brand_cobalt)),
        ) {
            val unit = size.height / DESIGN_HEIGHT
            // How much wider the screen is than the design, in design units. It is never negative.
            val extra = size.width / unit - DESIGN_WIDTH
            scale(unit, unit, pivot = Offset.Zero) {
                with(art) { draw(extra) }
            }
        }
        // Not drawn in the canvas: a vector painter keeps a bitmap at the size it was asked for,
        // so the canvas scale would make the wordmark soft.
        Image(
            painter = painterResource(R.drawable.ic_wordmark_remna),
            contentDescription = null,
            contentScale = ContentScale.FillWidth,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = height * (WORDMARK_TOP / DESIGN_HEIGHT))
                .width(height * (WORDMARK_WIDTH / DESIGN_HEIGHT)),
        )
    }
}

/**
 * The six objects and the small marks around them.
 *
 * All numbers are on the 390 x 312 design canvas. Each object has its own small canvas (its "box"),
 * and [sticker] places, turns and scales that box. The paths are built once here, not on every
 * frame.
 */
private class HeroArt(
    private val ink: Color,
    private val lime: Color,
    private val date: TextLayoutResult,
    private val letters: TextLayoutResult,
) {
    private val soft = RemnaColors.Outline

    private val shadow = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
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

    /**
     * Draws everything. [extra] is the width the screen has beyond the design. Objects on the left
     * stay where they are, objects on the right move by all of it, and objects in the middle move
     * by half. So the two sides stay at their edges and the middle stays under the wordmark.
     */
    fun DrawScope.draw(extra: Float) {
        val middle = extra / 2f
        drawCalendar()
        drawPin(shift = middle)
        drawFlashcard(shift = extra)
        drawContact()
        drawTasks()
        drawNote(shift = extra)

        drawSparkle(left = 118f, top = 84f, size = 16f, color = lime)
        drawSparkle(left = 226f + middle, top = 214f, size = 20f, color = lime)
        drawSparkle(left = 196f + middle, top = 266f, size = 10f, color = Color.White.copy(alpha = 0.7f))
        drawDot(x = 143f + middle, y = 43f, radius = 3f)
        drawDot(x = 212.5f + middle, y = 96.5f, radius = 2.5f)
        drawDot(x = 24.5f, y = 240.5f, radius = 2.5f)
        drawDot(x = 365f + extra, y = 161f, radius = 3f)
    }

    /**
     * Event: a calendar page with a date.
     *
     * The header is ink and not lime, because the status bar clock is on top of it and the clock
     * is white.
     */
    private fun DrawScope.drawCalendar() = sticker(
        left = -26f,
        top = -8f,
        width = 132f,
        box = Size(120f, 120f),
        degrees = -14f,
        outline = calendarBody,
    ) {
        drawPath(calendarBody, Color.White)
        drawPath(calendarBand, ink)
        drawRoundRect(lime, topLeft = Offset(32f, 2f), size = Size(10f, 22f), cornerRadius = CornerRadius(5f))
        drawRoundRect(lime, topLeft = Offset(78f, 2f), size = Size(10f, 22f), cornerRadius = CornerRadius(5f))
        drawText(date, color = ink, topLeft = Offset(60f - date.size.width / 2f, 98f - date.firstBaseline))
    }

    /** Place: a map pin. It is right of the centre, so a centre camera cutout does not cover it. */
    private fun DrawScope.drawPin(shift: Float) = sticker(
        left = 232f + shift,
        top = -24f,
        width = 58f,
        box = Size(96f, 124f),
        degrees = 14f,
        outline = pin,
    ) {
        drawPath(pin, lime)
        drawCircle(ink, radius = 16f, center = Offset(48f, 45f))
    }

    /** Word: a flashcard. It starts below the status bar, because the icons there are white too. */
    private fun DrawScope.drawFlashcard(shift: Float) = sticker(
        left = 290f + shift,
        top = 52f,
        width = 132f,
        box = Size(150f, 104f),
        degrees = 11f,
        outline = flashcard,
    ) {
        drawPath(flashcard, Color.White)
        drawText(letters, color = ink, topLeft = Offset(22f, 60f - letters.firstBaseline))
        bar(soft, left = 22f, top = 74f, width = 62f, height = 8f)
        drawCircle(lime, radius = 10f, center = Offset(112f, 32f))
    }

    /** Contact: a round profile picture. */
    private fun DrawScope.drawContact() = sticker(
        left = 18f,
        top = 140f,
        width = 72f,
        box = Size(120f, 120f),
        degrees = -6f,
        outline = face,
    ) {
        drawPath(face, Color.White)
        drawCircle(ink, radius = 19f, center = Offset(60f, 46f))
        // The shoulders are an oval that continues below the circle, so the circle cuts it.
        clipPath(face) {
            drawOval(ink, topLeft = Offset(22f, 78f), size = Size(76f, 64f))
        }
    }

    /** Task: a list with the first row checked. */
    private fun DrawScope.drawTasks() = sticker(
        left = 44f,
        top = 222f,
        width = 124f,
        box = Size(130f, 130f),
        degrees = -9f,
        outline = taskCard,
    ) {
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

    /** Note: a sheet with a folded corner and a lime tag. */
    private fun DrawScope.drawNote(shift: Float) = sticker(
        left = 262f + shift,
        top = 176f,
        width = 126f,
        box = Size(110f, 130f),
        degrees = 9f,
        outline = noteSheet,
    ) {
        drawPath(noteSheet, Color.White)
        drawPath(noteFold, soft)
        bar(ink, left = 20f, top = 52f, width = 56f, height = 8f)
        bar(soft, left = 20f, top = 70f, width = 70f, height = 8f)
        bar(soft, left = 20f, top = 88f, width = 46f, height = 8f)
        bar(lime, left = 20f, top = 104f, width = 50f, height = 13f)
    }

    /**
     * Draws one object. [box] is the object's own canvas. It is placed at [left], [top] with the
     * given [width], and turned by [degrees] around its centre. [outline] is the shape of the
     * object, used for the shadow under it.
     */
    private inline fun DrawScope.sticker(
        left: Float,
        top: Float,
        width: Float,
        box: Size,
        degrees: Float,
        outline: Path,
        block: DrawScope.() -> Unit,
    ) {
        val boxScale = width / box.width
        withTransform({
            translate(left, top)
            rotate(degrees, pivot = Offset(width / 2f, box.height * boxScale / 2f))
            scale(boxScale, boxScale, pivot = Offset.Zero)
        }) {
            drawIntoCanvas { canvas ->
                canvas.save()
                canvas.translate(0f, SHADOW_DROP / boxScale)
                canvas.nativeCanvas.drawPath(outline.asAndroidPath(), shadow)
                canvas.restore()
            }
            block()
        }
    }

    /** A bar with fully round ends: a line of text in a picture. */
    private fun DrawScope.bar(color: Color, left: Float, top: Float, width: Float, height: Float) {
        drawRoundRect(color, Offset(left, top), Size(width, height), CornerRadius(height / 2f))
    }

    private fun DrawScope.drawSparkle(left: Float, top: Float, size: Float, color: Color) {
        withTransform({
            translate(left, top)
            scale(size / SPARKLE_BOX, size / SPARKLE_BOX, pivot = Offset.Zero)
        }) {
            drawPath(sparkle, color)
        }
    }

    private fun DrawScope.drawDot(x: Float, y: Float, radius: Float) {
        drawCircle(Color.White.copy(alpha = 0.35f), radius = radius, center = Offset(x, y))
    }
}

private fun roundRectPath(left: Float, top: Float, width: Float, height: Float, radius: Float) = Path().apply {
    addRoundRect(RoundRect(left, top, left + width, top + height, CornerRadius(radius)))
}

/**
 * Measures the text on an object. [size] is in design units, not sp: the canvas scale makes it the
 * right size on screen, and the user's font size setting must not change a picture.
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

private val HeroShape = RoundedCornerShape(bottomStart = 48.dp, bottomEnd = 48.dp)
private val MaxHeight = 312.dp

// The design canvas. The hero keeps this ratio on a phone narrower than 390dp.
private const val DESIGN_WIDTH = 390f
private const val DESIGN_HEIGHT = 312f

// The wordmark, on the design canvas. It is centred, so it needs no left position.
private const val WORDMARK_TOP = 138f
private const val WORDMARK_WIDTH = 176f

// The text on the calendar and the flashcard. It is part of the picture and is not translated.
private const val CALENDAR_DATE = "14"
private const val CALENDAR_DATE_SIZE = 46f
private const val FLASHCARD_LETTERS = "Aa"
private const val FLASHCARD_LETTERS_SIZE = 44f

private const val SPARKLE_BOX = 12f

// The shadow under each object. Android 8 (API 26 and 27) does not blur it, so it is a plain
// darker shape there.
private const val SHADOW_ALPHA = 0.28f
private const val SHADOW_BLUR = 14f
private const val SHADOW_DROP = 10f

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 412)
@Composable
private fun WelcomeArtPreview() {
    RemnaTheme {
        WelcomeArt()
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 320)
@Composable
private fun WelcomeArtCompactPreview() {
    RemnaTheme {
        WelcomeArt()
    }
}
