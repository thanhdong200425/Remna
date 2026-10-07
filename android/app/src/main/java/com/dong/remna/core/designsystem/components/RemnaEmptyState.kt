package com.dong.remna.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme

/** Which illustration an empty state wears. Port of `empty-state.tsx`'s `art`. */
enum class RemnaEmptyArt {
    Library,
    Unsupported,
}

/**
 * Port of `expo/src/components/ui/empty-state.tsx`.
 *
 * The two illustrations are built from plain boxes, as the Expo component's own comment says, so
 * the app needs no vector illustration pipeline. Every measurement below is that stylesheet's.
 */
@Composable
fun RemnaEmptyState(art: RemnaEmptyArt, title: String, body: String, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = modifier.padding(horizontal = 12.dp),
    ) {
        when (art) {
            RemnaEmptyArt.Library -> LibraryArt()
            RemnaEmptyArt.Unsupported -> UnsupportedArt()
        }
        Text(
            text = title,
            style = RemnaTextStyles.EmptyTitle,
            color = RemnaColors.Heading,
            textAlign = TextAlign.Center,
        )
        Text(
            text = body,
            style = RemnaTextStyles.EmptyBody,
            color = RemnaColors.Muted,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Two overlapping cards, tilted apart, with a sparkle at each diagonal.
 *
 * The React Native original positions the cards absolutely with only a `left`, which in a centred
 * parent leaves them vertically centred — hence `Alignment.CenterStart` plus an x offset here,
 * rather than an offset from the top.
 */
@Composable
private fun LibraryArt() {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(width = 176.dp, height = 150.dp)) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = 26.dp)
                .size(width = 82.dp, height = 104.dp)
                .rotate(-9f)
                .clip(RoundedCornerShape(12.dp))
                .background(RemnaColors.PrimarySoft)
                .border(2.dp, RemnaColors.Outline, RoundedCornerShape(12.dp)),
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterVertically),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = 66.dp)
                .size(width = 86.dp, height = 108.dp)
                .rotate(7f)
                .clip(RoundedCornerShape(12.dp))
                .background(RemnaColors.Card)
                .border(2.dp, RemnaColors.Outline, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp),
        ) {
            TextLine(widthFraction = 1f)
            TextLine(widthFraction = 1f)
            TextLine(widthFraction = 0.62f)
        }
        RemnaIcon(
            name = RemnaIconName.Sparkle,
            size = 22.dp,
            tint = RemnaColors.Primary,
            modifier = Modifier.align(Alignment.TopStart).offset(x = 22.dp, y = 96.dp),
        )
        RemnaIcon(
            name = RemnaIconName.Sparkle,
            size = 28.dp,
            tint = RemnaColors.Primary,
            modifier = Modifier.align(Alignment.TopEnd).offset(x = (-8).dp, y = 12.dp),
        )
    }
}

/** One dashed card and an alert disc: the screenshot Remna could not read. */
@Composable
private fun UnsupportedArt() {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(width = 176.dp, height = 150.dp)) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
            modifier = Modifier
                .size(width = 86.dp, height = 108.dp)
                .dashedOutline()
                .padding(horizontal = 16.dp),
        ) {
            TextLine(widthFraction = 1f, faint = true)
            TextLine(widthFraction = 1f, faint = true)
            TextLine(widthFraction = 0.6f, faint = true)
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = (-18).dp, y = (-12).dp)
                .size(44.dp)
                .clip(RemnaRadii.Pill)
                .background(RemnaColors.ErrorSoft)
                .border(2.dp, RemnaColors.Error, RemnaRadii.Pill),
        ) {
            RemnaIcon(name = RemnaIconName.Alert, size = 24.dp, tint = RemnaColors.Error)
        }
    }
}

/**
 * `borderStyle: "dashed"` on a rounded rect.
 *
 * React Native leaves the dash pattern to the platform and does not state one, so the 6/4 below is
 * this port's choice rather than a ported number. It is the only measurement in either
 * illustration that is not taken from the stylesheet.
 */
private fun Modifier.dashedOutline(): Modifier = drawBehind {
    val strokeWidth = 2.dp.toPx()
    drawRoundRect(
        color = RemnaColors.Outline,
        topLeft = Offset(strokeWidth / 2, strokeWidth / 2),
        size = Size(size.width - strokeWidth, size.height - strokeWidth),
        cornerRadius = CornerRadius(12.dp.toPx()),
        style = Stroke(
            width = strokeWidth,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
        ),
    )
}

/** One of the grey bars standing in for a line of text. */
@Composable
private fun TextLine(widthFraction: Float, faint: Boolean = false) {
    Box(
        modifier = Modifier
            .fillMaxWidth(widthFraction)
            .height(4.dp)
            .clip(RemnaRadii.Pill)
            .background(if (faint) RemnaColors.Divider else RemnaColors.Outline),
    )
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360, heightDp = 380)
@Composable
private fun RemnaEmptyStateLibraryPreview() {
    RemnaTheme {
        RemnaEmptyState(
            art = RemnaEmptyArt.Library,
            title = "Nothing saved yet",
            body = "Share a screenshot to Remnas, or choose one here. Confirmed events and words " +
                "land in this list.",
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360, heightDp = 380)
@Composable
private fun RemnaEmptyStateUnsupportedPreview() {
    RemnaTheme {
        RemnaEmptyState(
            art = RemnaEmptyArt.Unsupported,
            title = "No event or word in this one",
            body = "The backend explains why; this preview stands in for that message.",
            modifier = Modifier.padding(16.dp),
        )
    }
}
