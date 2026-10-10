package com.dong.remna.core.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dong.remna.core.designsystem.components.RemnaCard
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaRadii

// The two things that make a two-minute wait read as work rather than as a hang. Both are ports of
// the animations in `expo/src/components/preview-screen.tsx`, at its durations, and they earn their
// place: `POST /analyses` can block for about 125 seconds with no progress signal of any kind from
// the backend, and a bare spinner over a still image for that long looks broken.
//
// They live in `core/ui` because two features show them: Preview during the first analysis, and the
// kind switch while the model reads the same screenshot again.

/** A dimming veil with a light line sweeping down it: "Remna is reading this". */
@Composable
fun ScanOverlay(imageHeight: Dp, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "scan")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = SWEEP_MILLIS, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "sweep",
    )

    Box(modifier = modifier.fillMaxSize().background(SCRIM)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = SWEEP_TOP + (imageHeight - SWEEP_BOTTOM_INSET - SWEEP_TOP) * progress)
                .height(3.dp)
                .background(SWEEP_LINE),
        )
    }
}

/**
 * A card-shaped placeholder, breathing, standing where the draft will appear.
 *
 * It promises the shape of the answer, which is the only honest thing that can be shown while the
 * model is still deciding what the answer is.
 */
@Composable
fun SkeletonCard(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val pulse by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = PULSE_MILLIS, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )

    RemnaCard(gap = 10.dp, modifier = modifier) {
        Bar(width = 84.dp, height = 10.dp, alpha = pulse)
        Bar(width = 210.dp, height = 18.dp, alpha = pulse)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .alpha(pulse)
                    .clip(RoundedCornerShape(12.dp))
                    .background(RemnaColors.FieldFill),
            )
            Box(
                modifier = Modifier
                    .width(116.dp)
                    .height(40.dp)
                    .alpha(pulse)
                    .clip(RoundedCornerShape(12.dp))
                    .background(RemnaColors.FieldFill),
            )
        }
    }
}

@Composable
private fun Bar(width: Dp, height: Dp, alpha: Float) {
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .alpha(alpha)
            .clip(RemnaRadii.Pill)
            .background(SKELETON_BAR),
    )
}

private const val SWEEP_MILLIS = 1_900
private const val PULSE_MILLIS = 700
private val SWEEP_TOP = 8.dp
private val SWEEP_BOTTOM_INSET = 12.dp

/** Literal in the Expo stylesheet, not palette tokens — these three exist only for this overlay. */
private val SCRIM = Color(0x6B131628)
private val SWEEP_LINE = Color(0xFFB9BEF5)
private val SKELETON_BAR = Color(0xFFDCDFEA)
