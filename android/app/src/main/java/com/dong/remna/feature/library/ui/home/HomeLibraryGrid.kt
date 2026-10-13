package com.dong.remna.feature.library.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dong.remna.R
import com.dong.remna.core.common.LibraryFilter
import com.dong.remna.core.common.kind
import com.dong.remna.core.designsystem.components.RemnaIcon
import com.dong.remna.core.designsystem.components.RemnaIconName
import com.dong.remna.core.designsystem.components.kindTone
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaShadows
import com.dong.remna.core.designsystem.theme.RemnaTheme
import com.dong.remna.feature.library.ui.labelRes

/**
 * The Library tiles of Home: "All", then one tile per kind, in the order of the chips of the
 * library. A tile has the colours of its kind and the number of saved items. A tap opens the
 * library with the chip of that tile chosen.
 *
 * The tiles are also the list of what Remnas reads from a screenshot. That list was one long
 * sentence in the card above until 2026-10-13. A new kind is a new tile now, not a longer sentence.
 *
 * A tile shows no number while it has no item: eight zeros say nothing to a new user.
 *
 * **Four tiles in a row, or two.** Four when the longest word fits a tile of that width, else two.
 * The words are measured, because the answer depends on the width of the phone, on the font size
 * of the user and on the language. A fixed width limit would be right for one of those only.
 */
@Composable
internal fun HomeLibraryGrid(
    count: (LibraryFilter) -> Int,
    onFilterClick: (LibraryFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val labels = LibraryFilter.entries.map { stringResource(it.labelRes()) }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // The style `Text` draws with: Material merges the style of a `Text` into the one of the theme.
    val labelStyle = LocalTextStyle.current.merge(TileLabelStyle)
    val widestLabel = remember(labels, labelStyle, measurer, density) {
        with(density) { labels.maxOf { measurer.measure(it, labelStyle, maxLines = 1).size.width }.toDp() }
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val tileAtFour = (maxWidth - TileGap * (WIDE_COLUMNS - 1)) / WIDE_COLUMNS
        val columns = if (widestLabel + TilePadding * 2 <= tileAtFour) WIDE_COLUMNS else NARROW_COLUMNS

        Column(verticalArrangement = Arrangement.spacedBy(TileGap)) {
            LibraryFilter.entries.chunked(columns).forEach { row ->
                // The tiles of a row are as tall as the tallest one, which matters at a large font.
                Row(
                    horizontalArrangement = Arrangement.spacedBy(TileGap),
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                ) {
                    row.forEach { filter ->
                        LibraryTile(
                            filter = filter,
                            count = count(filter),
                            onClick = { onFilterClick(filter) },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryTile(filter: LibraryFilter, count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val kind = filter.kind
    // "All" is not a kind, so it has no kind colours. It is a white card, like a row of the list.
    val tone = kind?.let { kindTone(it) }
    val background = tone?.background ?: RemnaColors.Card
    val ink = tone?.color ?: RemnaColors.Body
    val label = stringResource(filter.labelRes())
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    // One node for TalkBack: "Events, 4", or only "Events" for a tile with no number.
    val description = if (count > 0) stringResource(R.string.home_tile_with_count, label, count) else label

    Column(
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .heightIn(min = TileMinHeight)
            .alpha(if (pressed) PRESSED_ALPHA else 1f)
            .then(if (tone == null) Modifier.dropShadow(TileShape, RemnaShadows.Card) else Modifier)
            .clip(TileShape)
            .background(background)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(TilePadding)
            .clearAndSetSemantics { contentDescription = description },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            RemnaIcon(
                name = tone?.icon ?: RemnaIconName.Library,
                size = 22.dp,
                tint = if (tone == null) RemnaColors.Muted else ink,
            )
            Spacer(Modifier.weight(1f))
            if (count > 0) {
                Text(
                    text = count.toString(),
                    style = TileCountStyle,
                    color = if (tone == null) RemnaColors.Heading else ink,
                    maxLines = 1,
                )
            }
        }
        Text(
            text = label,
            style = TileLabelStyle,
            color = ink,
            maxLines = 1,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

private const val WIDE_COLUMNS = 4
private const val NARROW_COLUMNS = 2
private const val PRESSED_ALPHA = 0.85f

// 6dp and 7dp, and not the 8dp of the rest of Home, for one reason: with them "Reminders" fits a
// tile on a 360dp phone, where a tile is 75.5dp wide. `HomeScreenTest` checks that width.
private val TileGap: Dp = 6.dp
private val TilePadding: Dp = 7.dp
private val TileMinHeight: Dp = 84.dp
private val TileShape = RoundedCornerShape(18.dp)

// Local to the tile, like the title style of the intro: nothing else in the app uses them.
// Both name their letter spacing and line height. A style that does not takes them from the
// Material theme, and its 0.5sp letter spacing makes the longest word too wide for four tiles in a
// row on a 360dp phone.
private val TileLabelStyle = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight.SemiBold,
    fontSize = 12.sp,
    lineHeight = 16.sp,
    letterSpacing = 0.sp,
)

private val TileCountStyle = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight.Bold,
    fontSize = 17.sp,
    lineHeight = 22.sp,
    letterSpacing = 0.sp,
)

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun HomeLibraryGridPreview() {
    val counts = mapOf(LibraryFilter.All to 14, LibraryFilter.Vocabulary to 9, LibraryFilter.Place to 3)
    RemnaTheme {
        HomeLibraryGrid(count = { counts[it] ?: 0 }, onFilterClick = {}, modifier = Modifier.padding(20.dp))
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 320, fontScale = 1.3f)
@Composable
private fun HomeLibraryGridCompactPreview() {
    RemnaTheme { HomeLibraryGrid(count = { 0 }, onFilterClick = {}, modifier = Modifier.padding(20.dp)) }
}
