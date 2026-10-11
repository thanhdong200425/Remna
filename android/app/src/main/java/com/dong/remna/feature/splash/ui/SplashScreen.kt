package com.dong.remna.feature.splash.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.min
import com.dong.remna.R
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.ui.PeekMascot
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The splash: Peek rises from the bottom edge, then the wordmark and the tagline move in, then
 * Peek blinks once. The user chose this design on 2026-10-07.
 *
 * It is drawn on top of the app, not in place of it, so Home loads its data while the animation
 * plays. It takes every touch, so nothing under it can be pressed.
 *
 * When the user has turned animations off in the system settings, each animation jumps to its end
 * and the finished picture stays for the same [SPLASH_MILLIS].
 *
 * @param onFinished called once, [SPLASH_MILLIS] after the splash first appears.
 */
@Composable
fun SplashScreen(onFinished: () -> Unit, modifier: Modifier = Modifier) {
    val rise = remember { Animatable(RISE_START) }
    val wordmark = remember { Animatable(0f) }
    val tagline = remember { Animatable(0f) }
    val eyeOpen = remember { Animatable(1f) }
    val currentOnFinished by rememberUpdatedState(onFinished)

    LaunchedEffect(Unit) {
        launch {
            rise.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = RISE_MILLIS
                    RISE_START at 0 using RiseEasing
                    RISE_OVERSHOOT at RISE_OVERSHOOT_MILLIS using RiseEasing
                },
            )
        }
        launch {
            delay(WORDMARK_DELAY_MILLIS)
            wordmark.animateTo(1f, tween(FADE_UP_MILLIS, easing = FadeUpEasing))
        }
        launch {
            delay(TAGLINE_DELAY_MILLIS)
            tagline.animateTo(1f, tween(FADE_UP_MILLIS, easing = FadeUpEasing))
        }
        launch {
            delay(BLINK_DELAY_MILLIS)
            eyeOpen.animateTo(EYE_CLOSED, tween(BLINK_CLOSE_MILLIS))
            eyeOpen.animateTo(1f, tween(BLINK_OPEN_MILLIS))
        }
        delay(SPLASH_MILLIS)
        currentOnFinished()
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colorResource(R.color.brand_cobalt))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            },
    ) {
        // Every size below is a fraction of one unit. The unit is the screen width on a phone. On
        // a wide or short window it is smaller, so the layout keeps its phone proportions.
        val unit = min(maxWidth, maxHeight * PHONE_WIDTH_TO_HEIGHT)
        val taglineSize = with(LocalDensity.current) { (unit * TAGLINE_SIZE).toSp() }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = unit * WORDMARK_TOP),
        ) {
            Image(
                painter = painterResource(R.drawable.ic_wordmark_remna),
                contentDescription = stringResource(R.string.splash_wordmark),
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .width(unit * WORDMARK_WIDTH)
                    .graphicsLayer {
                        alpha = wordmark.value
                        translationY = (1f - wordmark.value) * (unit * WORDMARK_SHIFT).toPx()
                    },
            )
            Spacer(Modifier.height(unit * TAGLINE_GAP))
            Text(
                text = stringResource(R.string.splash_tagline),
                style = TextStyle(
                    fontFamily = FontFamily.Default,
                    fontWeight = FontWeight.Medium,
                    fontSize = taglineSize,
                ),
                color = Color.White.copy(alpha = TAGLINE_ALPHA),
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    alpha = tagline.value
                    translationY = (1f - tagline.value) * (unit * TAGLINE_SHIFT).toPx()
                },
            )
        }

        PeekMascot(
            eyeOpen = { eyeOpen.value },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .width(unit * MASCOT_WIDTH)
                .graphicsLayer { translationY = rise.value * size.height },
        )
    }
}

/** How long the splash stays before it asks to be removed. */
const val SPLASH_MILLIS = 1_500L

// The timeline, in milliseconds from the first frame.
private const val RISE_MILLIS = 700
private const val RISE_OVERSHOOT_MILLIS = 455
private const val WORDMARK_DELAY_MILLIS = 450L
private const val TAGLINE_DELAY_MILLIS = 600L
private const val FADE_UP_MILLIS = 500
private const val BLINK_DELAY_MILLIS = 1_050L
private const val BLINK_CLOSE_MILLIS = 90
private const val BLINK_OPEN_MILLIS = 110

// Peek's vertical offset as a fraction of its own height: it starts 75% below its place, passes it
// by 4%, then comes back to it.
private const val RISE_START = 0.75f
private const val RISE_OVERSHOOT = -0.04f
private const val EYE_CLOSED = 0.08f

private val RiseEasing = CubicBezierEasing(0.2f, 0.9f, 0.3f, 1f)

// The CSS keyword `ease`, which the approved design uses for the two text lines.
private val FadeUpEasing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)

// The approved design is 9 wide and 19 tall.
private const val PHONE_WIDTH_TO_HEIGHT = 9f / 19f

// Sizes and positions, each as a fraction of the unit. They are the numbers of the approved
// design. The wordmark numbers come from the font: at a text size of 0.15 units the word "remnas"
// is 0.4909 units wide (3272.98 font units) and its top is 0.5632 units from the top of the screen.
private const val WORDMARK_TOP = 0.5632f
private const val WORDMARK_WIDTH = 0.4909f
private const val WORDMARK_SHIFT = 0.06f
private const val TAGLINE_GAP = 0.0534f
private const val TAGLINE_SIZE = 0.043f
private const val TAGLINE_SHIFT = 0.0224f
private const val TAGLINE_ALPHA = 0.88f
private const val MASCOT_WIDTH = 0.78f

@Preview(widthDp = 412, heightDp = 915)
@Composable
private fun SplashScreenPreview() {
    RemnaTheme { SplashScreen(onFinished = {}) }
}
