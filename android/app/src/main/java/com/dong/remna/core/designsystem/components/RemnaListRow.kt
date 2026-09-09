package com.dong.remna.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaShadows
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.core.domain.analysis.AnalysisKind

/**
 * One saved item in a list. Port of `expo/src/components/ui/list-row.tsx`.
 *
 * The corner radius is `radii.card - 2` in the Expo style — a row is a slightly tighter card, on
 * purpose, so a stack of them does not read as one soft blob.
 *
 * The whole row is announced as a single node reading "Event: Team planning. Tomorrow, 09:00", the
 * label the Expo component composes by hand; the chevron and the icon tile stay silent because they
 * carry no information the label does not.
 */
@Composable
fun RemnaListRow(
    kind: AnalysisKind,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tone = kindTone(kind)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val label = "${stringResource(tone.labelRes)}: $title. $subtitle"

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (pressed) PRESSED_ALPHA else 1f)
            .dropShadow(RowShape, RemnaShadows.Card)
            .clip(RowShape)
            .background(RemnaColors.Card)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(14.dp)
            .clearAndSetSemantics { contentDescription = label },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(tone.background),
        ) {
            RemnaIcon(name = tone.icon, size = 22.dp, tint = tone.color)
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = title,
                style = RemnaTextStyles.RowTitle,
                color = RemnaColors.Heading,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = RemnaTextStyles.RowSubtitle,
                color = RemnaColors.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        RemnaIcon(name = RemnaIconName.Chevron, size = 20.dp, tint = RemnaColors.IconMuted)
    }
}

/** `radii.card - 2`. */
private val RowShape = RoundedCornerShape(20.dp)
private const val PRESSED_ALPHA = 0.85f

@Preview(showBackground = true, backgroundColor = 0xFFE9ECF6, widthDp = 360)
@Composable
private fun RemnaListRowPreview() {
    RemnaTheme {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            RemnaListRow(
                kind = AnalysisKind.Calendar,
                title = "Team planning",
                subtitle = "Tomorrow, 09:00 – 10:00",
                onClick = {},
            )
            RemnaListRow(
                kind = AnalysisKind.Vocabulary,
                title = "skepticism",
                subtitle = "An attitude of doubting.",
                onClick = {},
            )
        }
    }
}
