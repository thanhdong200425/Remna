package com.dong.remna.feature.auth.ui.welcome

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dong.remna.R
import com.dong.remna.core.designsystem.components.RemnaIcon
import com.dong.remna.core.designsystem.components.RemnaIconName
import com.dong.remna.core.designsystem.components.kindTone
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaShadows
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.analysis.AnalysisKind
import java.util.Locale

private val ArtCardShape = RoundedCornerShape(12.dp)
private val BarShape = RoundedCornerShape(3.dp)

/**
 * A small picture of what Remna does: a screenshot goes in, an event and a word come out.
 *
 * It is decoration only, so it is hidden from accessibility services. Everything is drawn with
 * layout and theme colours, with no image file.
 */
@Composable
internal fun WelcomeArt(modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        modifier = modifier
            .fillMaxWidth()
            .clip(RemnaRadii.CardShape)
            .background(RemnaColors.SurfaceTonal)
            .padding(horizontal = 14.dp, vertical = 16.dp)
            .clearAndSetSemantics {},
    ) {
        ScreenshotCard()
        RemnaIcon(name = RemnaIconName.Chevron, size = 20.dp, tint = RemnaColors.Muted)
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            // 200dp is wide enough for the event text on a 360dp phone. A narrower screen cuts it.
            modifier = Modifier.weight(1f, fill = false).widthIn(max = 200.dp),
        ) {
            ResultCard(kind = AnalysisKind.Calendar, text = stringResource(R.string.auth_art_event_text))
            ResultCard(kind = AnalysisKind.Vocabulary, text = stringResource(R.string.auth_art_word_text))
        }
    }
}

/** The screenshot: a tilted white card with five grey bars. The middle bar is the highlight. */
@Composable
private fun ScreenshotCard() {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .size(width = 68.dp, height = 98.dp)
            .rotate(-5f)
            .clip(ArtCardShape)
            .background(RemnaColors.Card)
            .border(1.dp, RemnaColors.Outline, ArtCardShape)
            .padding(horizontal = 8.dp, vertical = 9.dp),
    ) {
        Bar(widthFraction = 0.6f)
        Bar()
        Box(
            Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(BarShape)
                .background(RemnaColors.PrimarySoft)
                .border(1.dp, RemnaColors.Primary, BarShape),
        )
        Bar()
        Bar(widthFraction = 0.6f)
    }
}

@Composable
private fun Bar(widthFraction: Float = 1f) {
    Box(
        Modifier
            .fillMaxWidth(widthFraction)
            .height(5.dp)
            .clip(BarShape)
            .background(RemnaColors.Divider),
    )
}

/**
 * One result: the kind badge over one line of text.
 *
 * The badge is drawn here and is not `RemnaTypeBadge`. That one is 28dp tall with an icon, which is
 * too large for this picture. The colours and the label still come from `kindTone`.
 */
@Composable
private fun ResultCard(kind: AnalysisKind, text: String) {
    val tone = kindTone(kind)
    Column(
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .dropShadow(ArtCardShape, RemnaShadows.Chip)
            .clip(ArtCardShape)
            .background(RemnaColors.Card)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(
            text = stringResource(tone.labelRes).uppercase(Locale.ROOT),
            style = RemnaTextStyles.BadgeLabel.copy(fontSize = 9.5.sp),
            color = tone.color,
            modifier = Modifier
                .clip(RemnaRadii.Pill)
                .background(tone.background)
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
        Text(
            text = text,
            style = RemnaTextStyles.ChipLabel.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
            color = RemnaColors.Heading,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun WelcomeArtPreview() {
    RemnaTheme {
        WelcomeArt(modifier = Modifier.padding(20.dp))
    }
}
