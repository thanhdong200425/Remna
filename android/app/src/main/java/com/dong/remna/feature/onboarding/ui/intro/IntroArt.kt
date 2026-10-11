package com.dong.remna.feature.onboarding.ui.intro

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dong.remna.R
import com.dong.remna.core.designsystem.components.RemnaIcon
import com.dong.remna.core.designsystem.components.RemnaIconName
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.ui.KindSticker
import com.dong.remna.core.ui.KindStickerImage
import com.dong.remna.core.ui.PeekMascot
import com.dong.remna.core.ui.rememberKindStickerArt

/**
 * The picture of intro page 1: Peek looks over a screenshot, and an arrow goes from the screenshot
 * to a calendar page. One screenshot goes in, one result comes out.
 *
 * All numbers are on a 360 x 425 canvas, the one of the approved drawing.
 */
@Composable
internal fun ScreenshotToResultArt(modifier: Modifier = Modifier) {
    val lime = colorResource(R.color.brand_lime)
    val stickers = rememberKindStickerArt()
    val arrow = remember {
        Path().apply {
            moveTo(178f, 222f)
            lineTo(212f, 222f)
            moveTo(200f, 208f)
            lineTo(214f, 222f)
            lineTo(200f, 236f)
        }
    }

    FitToDesign(width = 360.dp, height = 425.dp, modifier = modifier) {
        // Peek is drawn first, so the screenshot covers its lower part.
        PeekMascot(eyeOpen = { 1f }, modifier = Modifier.offset(x = 44.dp, y = 44.dp).width(96.dp))
        ScreenshotCard(modifier = Modifier.offset(x = 28.dp, y = 128.dp).rotate(-6f))
        Canvas(modifier = Modifier.fillMaxSize()) {
            val unit = 1.dp.toPx()
            scale(unit, unit, pivot = Offset.Zero) {
                drawPath(arrow, lime, style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                with(stickers) {
                    drawSparkle(left = 296f, top = 96f, size = 18f, color = lime)
                    drawSparkle(left = 58f, top = 362f, size = 10.8f, color = Color.White.copy(alpha = 0.7f))
                    drawSparkle(left = 226f, top = 332f, size = 14.4f, color = lime)
                }
            }
        }
        KindStickerImage(
            kind = KindSticker.Event,
            modifier = Modifier.offset(x = 214.dp, y = 150.dp).width(138.dp).rotate(8f),
        )
    }
}

/** A small picture of a screenshot: a dark image with two lines of text, and three lines under it. */
@Composable
private fun ScreenshotCard(modifier: Modifier = Modifier) {
    val ink = colorResource(R.color.brand_ink)
    val lime = colorResource(R.color.brand_lime)
    val shape = RoundedCornerShape(21.dp)
    Column(
        verticalArrangement = Arrangement.spacedBy(13.dp),
        modifier = modifier
            .size(width = 127.dp, height = 194.dp)
            .dropShadow(shape, Shadow(radius = 8.dp, color = ink.copy(alpha = 0.32f), offset = DpOffset(0.dp, 7.dp)))
            .clip(shape)
            .background(Color.White)
            .padding(11.dp),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(9.dp, Alignment.Bottom),
            modifier = Modifier
                .fillMaxWidth()
                .height(97.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(ink)
                .padding(start = 11.dp, bottom = 16.dp),
        ) {
            Line(width = 70.dp, height = 12.dp, color = Color.White.copy(alpha = 0.85f))
            Line(width = 46.dp, height = 12.dp, color = lime)
        }
        Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Line(width = 94.dp, height = 11.dp, color = RemnaColors.Outline)
            Line(width = 70.dp, height = 11.dp, color = RemnaColors.Outline)
            Line(width = 84.dp, height = 11.dp, color = RemnaColors.Outline)
        }
    }
}

@Composable
private fun Line(width: Dp, height: Dp, color: Color) {
    Box(Modifier.size(width = width, height = height).clip(RemnaRadii.Pill).background(color))
}

/** The picture of intro page 2: the six kinds, three in a row, each with its name. */
@Composable
internal fun SixKindsArt(modifier: Modifier = Modifier) {
    FitToDesign(width = 360.dp, height = 290.dp, modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(34.dp), modifier = Modifier.padding(horizontal = 22.dp)) {
            IntroKind.entries.chunked(KINDS_IN_A_ROW).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    row.forEach { kind ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                            modifier = Modifier.weight(1f).height(128.dp),
                        ) {
                            KindStickerImage(kind = kind.sticker, size = 86.dp, shadow = false)
                            Spacer(Modifier.height(12.dp))
                            Text(text = stringResource(kind.label), style = KindLabelStyle, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

/** The picture of intro page 3: one row for each kind, with the app that gets the result. */
@Composable
internal fun KindToAppArt(modifier: Modifier = Modifier) {
    val lime = colorResource(R.color.brand_lime)
    FitToDesign(width = 360.dp, height = 362.dp, modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(horizontal = 22.dp)) {
            IntroKind.entries.forEach { kind ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                        .padding(horizontal = 16.dp),
                ) {
                    Box(modifier = Modifier.width(38.dp)) {
                        KindStickerImage(kind = kind.sticker, size = 30.dp, shadow = false)
                    }
                    Text(
                        text = stringResource(kind.label),
                        style = RouteLabelStyle,
                        color = Color.White,
                        modifier = Modifier.weight(1f),
                    )
                    RemnaIcon(name = RemnaIconName.Forward, size = 16.dp, tint = Color.White)
                    Text(
                        text = stringResource(kind.goesTo),
                        style = RouteLabelStyle.copy(fontWeight = FontWeight.Bold),
                        color = lime,
                    )
                }
            }
        }
    }
}

/**
 * Shows [content] at a fixed design size, and scales the whole picture to fit the space it gets.
 *
 * A picture on the intro takes the free space of the page, which is different on every phone. The
 * numbers inside stay the ones of the drawing. The picture is not read by accessibility services:
 * the title and the text of the page say the same thing.
 */
@Composable
private fun FitToDesign(width: Dp, height: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    BoxWithConstraints(contentAlignment = Alignment.Center, modifier = modifier.clearAndSetSemantics {}) {
        val fit = minOf(maxWidth / width, maxHeight / height).coerceAtMost(MAX_ART_SCALE)
        Box(
            modifier = Modifier
                // requiredSize, not size: the picture is laid out at its design size also when
                // the space is smaller. The scale below then makes it fit.
                .requiredSize(width = width, height = height)
                .graphicsLayer {
                    scaleX = fit
                    scaleY = fit
                },
        ) {
            content()
        }
    }
}

// The pictures stop growing here, so they do not look too big on a tablet.
private const val MAX_ART_SCALE = 1.3f

private const val KINDS_IN_A_ROW = 3

private val KindLabelStyle = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight.SemiBold,
    fontSize = 15.sp,
)
private val RouteLabelStyle = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight.SemiBold,
    fontSize = 15.5.sp,
)

@Preview(showBackground = true, backgroundColor = 0xFF2B4BFF, widthDp = 360, heightDp = 425)
@Composable
private fun ScreenshotToResultArtPreview() {
    RemnaTheme { ScreenshotToResultArt(Modifier.fillMaxSize()) }
}

@Preview(showBackground = true, backgroundColor = 0xFF2B4BFF, widthDp = 360, heightDp = 425)
@Composable
private fun SixKindsArtPreview() {
    RemnaTheme { SixKindsArt(Modifier.fillMaxSize()) }
}

@Preview(showBackground = true, backgroundColor = 0xFF2B4BFF, widthDp = 360, heightDp = 425)
@Composable
private fun KindToAppArtPreview() {
    RemnaTheme { KindToAppArt(Modifier.fillMaxSize()) }
}
