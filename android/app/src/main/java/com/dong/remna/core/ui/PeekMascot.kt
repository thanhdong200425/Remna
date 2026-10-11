package com.dong.remna.core.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.tooling.preview.Preview
import com.dong.remna.R

/**
 * Peek, the app mascot. The splash screen and the onboarding intro draw it.
 *
 * The shapes and their coordinates are the ones in `res/drawable/ic_launcher_foreground.xml`, on
 * the same 108-unit canvas. Keep the two files the same. It is drawn here instead of loaded from
 * that drawable for one reason: the eyes must scale on their own to blink.
 *
 * The composable is as wide as its modifier says and keeps the ratio of the visible part of the
 * canvas. The body continues below the bottom edge, so no gap opens under it while it moves.
 *
 * @param eyeOpen 1 is a fully open eye, 0 is a closed one.
 */
@Composable
fun PeekMascot(eyeOpen: () -> Float, modifier: Modifier = Modifier) {
    val ink = colorResource(R.color.brand_ink)
    val lime = colorResource(R.color.brand_lime)
    val body = remember { bodyPath() }
    val sparkle = remember { sparklePath() }

    Canvas(modifier = modifier.aspectRatio(VISIBLE_WIDTH / VISIBLE_HEIGHT)) {
        val unit = size.width / VISIBLE_WIDTH
        withTransform({
            scale(unit, unit, pivot = Offset.Zero)
            translate(-VISIBLE_LEFT, -VISIBLE_TOP)
        }) {
            drawPath(body, Color.White)
            scale(scaleX = 1f, scaleY = eyeOpen(), pivot = Offset(CANVAS_CENTER, EYE_Y)) {
                drawCircle(ink, radius = 5f, center = Offset(44f, EYE_Y))
                drawCircle(ink, radius = 5f, center = Offset(64f, EYE_Y))
                drawCircle(Color.White, radius = 1.7f, center = Offset(45.7f, 62.2f))
                drawCircle(Color.White, radius = 1.7f, center = Offset(65.7f, 62.2f))
            }
            drawCircle(lime, radius = 3.2f, center = Offset(35.5f, 74f))
            drawCircle(lime, radius = 3.2f, center = Offset(72.5f, 74f))
            drawPath(sparkle, lime)
            drawPath(sparkle, lime, style = Stroke(width = 1.5f, join = StrokeJoin.Round))
        }
    }
}

private fun bodyPath() = Path().apply {
    moveTo(24f, BODY_BOTTOM)
    lineTo(24f, 72f)
    quadraticTo(24f, 46f, 54f, 46f)
    quadraticTo(84f, 46f, 84f, 72f)
    lineTo(84f, BODY_BOTTOM)
    close()
}

private fun sparklePath() = Path().apply {
    moveTo(73f, 27f)
    quadraticTo(74f, 32f, 79f, 33f)
    quadraticTo(74f, 34f, 73f, 39f)
    quadraticTo(72f, 34f, 67f, 33f)
    quadraticTo(72f, 32f, 73f, 27f)
    close()
}

// The part of the 108-unit icon canvas this composable shows: the launcher's 72-unit width, from
// just above the sparkle down to the bottom edge of the canvas.
private const val VISIBLE_LEFT = 18f
private const val VISIBLE_TOP = 26f
private const val VISIBLE_WIDTH = 72f
private const val VISIBLE_HEIGHT = 82f

private const val CANVAS_CENTER = 54f
private const val EYE_Y = 64f

// 22 units below the canvas. The icon stops at 108; the splash needs the extra length.
private const val BODY_BOTTOM = 130f

@Preview(backgroundColor = 0xFF2B4BFF, showBackground = true, widthDp = 320)
@Composable
private fun PeekMascotPreview() {
    PeekMascot(eyeOpen = { 1f })
}
