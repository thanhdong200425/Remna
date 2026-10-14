package com.dong.remna.feature.auth.ui.welcome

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.dong.remna.R
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.ui.KindSticker
import com.dong.remna.core.ui.KindStickerArt
import com.dong.remna.core.ui.rememberKindStickerArt

/**
 * The picture at the top of the sign-in screen: the wordmark on brand cobalt, with the six objects
 * from its drawing. They are an event, a place, a word, a contact, a task and a note. The intro
 * also names a reminder. This picture keeps the drawing.
 *
 * It is as wide as the screen and starts at the top edge, so the status bar is on top of it. The
 * edges cut the objects on purpose.
 *
 * [heightLimit] is the largest height the screen allows. The page gives it, so the form under the
 * picture stays on a short phone.
 *
 * It is decoration only, so it is hidden from accessibility services. Everything is drawn with
 * shapes, with no image file. The only resource is the wordmark vector. The six objects are
 * stickers in [KindStickerArt], which the onboarding screens use too.
 */
@Composable
internal fun WelcomeArt(modifier: Modifier = Modifier, heightLimit: Dp = MaxHeight) {
    val lime = colorResource(R.color.brand_lime)
    val stickers = rememberKindStickerArt()

    BoxWithConstraints(modifier = modifier.fillMaxWidth().clearAndSetSemantics {}) {
        // A narrow phone gets a shorter hero with the same proportions. A wide screen stops at
        // MaxHeight, so the hero does not take the whole screen on a tablet. A short screen stops
        // at heightLimit. Then the hero is wider than the design, the same as on a wide screen.
        val height = min(maxWidth * (DESIGN_HEIGHT / DESIGN_WIDTH), min(MaxHeight, heightLimit))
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
                drawHero(stickers, lime, extra)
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
 * The six stickers of this drawing and the small marks around them. All numbers are on the 390 x 312
 * design canvas. The reminder sticker is not here.
 *
 * [extra] is the width the screen has beyond the design. Objects on the left stay where they are,
 * objects on the right move by all of it, and objects in the middle move by half. So the two sides
 * stay at their edges and the middle stays under the wordmark.
 */
private fun DrawScope.drawHero(stickers: KindStickerArt, lime: Color, extra: Float) {
    val middle = extra / 2f
    // The calendar's ink header is under the status bar clock, which is white.
    hero(stickers, KindSticker.Event, left = -26f, top = -8f, width = 132f, degrees = -14f)
    // The pin is right of the centre, so a centre camera cutout does not cover it.
    hero(stickers, KindSticker.Place, left = 232f + middle, top = -24f, width = 58f, degrees = 14f)
    // The flashcard starts below the status bar, because the icons there are white too.
    hero(stickers, KindSticker.Word, left = 290f + extra, top = 52f, width = 132f, degrees = 11f)
    hero(stickers, KindSticker.Contact, left = 18f, top = 140f, width = 72f, degrees = -6f)
    hero(stickers, KindSticker.Task, left = 44f, top = 222f, width = 124f, degrees = -9f)
    hero(stickers, KindSticker.Note, left = 262f + extra, top = 176f, width = 126f, degrees = 9f)

    with(stickers) {
        drawSparkle(left = 118f, top = 84f, size = 16f, color = lime)
        drawSparkle(left = 226f + middle, top = 214f, size = 20f, color = lime)
        drawSparkle(left = 196f + middle, top = 266f, size = 10f, color = Color.White.copy(alpha = 0.7f))
    }
    drawDot(x = 143f + middle, y = 43f, radius = 3f)
    drawDot(x = 212.5f + middle, y = 96.5f, radius = 2.5f)
    drawDot(x = 24.5f, y = 240.5f, radius = 2.5f)
    drawDot(x = 365f + extra, y = 161f, radius = 3f)
}

/** One sticker of the hero. The shadow is the same distance under every sticker. */
private fun DrawScope.hero(
    stickers: KindStickerArt,
    kind: KindSticker,
    left: Float,
    top: Float,
    width: Float,
    degrees: Float,
) = with(stickers) {
    placeSticker(kind, left = left, top = top, width = width, degrees = degrees, shadowDrop = SHADOW_DROP)
}

private fun DrawScope.drawDot(x: Float, y: Float, radius: Float) {
    drawCircle(Color.White.copy(alpha = 0.35f), radius = radius, center = Offset(x, y))
}

private val HeroShape = RoundedCornerShape(bottomStart = 48.dp, bottomEnd = 48.dp)
private val MaxHeight = 312.dp

// The design canvas. The hero keeps this ratio on a phone narrower than 390dp, unless the screen
// is short too.
private const val DESIGN_WIDTH = 390f
private const val DESIGN_HEIGHT = 312f

// The wordmark, on the design canvas. It is centred, so it needs no left position.
private const val WORDMARK_TOP = 138f
private const val WORDMARK_WIDTH = 176f

// How far the shadow is under each sticker, on the design canvas.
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
