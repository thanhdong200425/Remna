package com.dong.remna.core.designsystem.components

import androidx.annotation.StringRes
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dong.remna.R
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaRadii
import com.dong.remna.core.designsystem.theme.RemnaShadows
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme

/**
 * The three tabs, in the order the bar shows them. Port of `floating-nav-bar.tsx`'s `active`.
 *
 * Profile is not in the Expo app. It was added on 2026-10-11.
 */
enum class RemnaNavTab(val icon: RemnaIconName, @param:StringRes val label: Int) {
    Home(RemnaIconName.Home, R.string.nav_home),
    Library(RemnaIconName.Library, R.string.nav_library),
    Profile(RemnaIconName.Profile, R.string.nav_profile),
}

/**
 * How much room a screen must leave at the bottom of its scrolling content so the bar does not sit
 * on top of the last row. [BAR_HEIGHT] plus the bottom padding plus a 16dp gap.
 */
val RemnaNavBarClearance: Dp = 92.dp

/**
 * The bar that floats over Home, Library and Profile: a small capsule holding the three tabs, and
 * the screenshot action as its own round button beside it.
 *
 * **This is the one design-system primitive that is not a 1:1 port of Expo** (approved 2026-09-16,
 * recorded in `android/PLAN.md`). Expo draws a single 68dp pill across the full width with a label
 * next to each icon and the action in the middle. Two destinations did not need that much chrome,
 * and the action repeated the button already sitting in Home's hero card. Splitting the two says
 * what each one is: the capsule moves you, the disc does something.
 *
 * The third tab, Profile, was added on 2026-10-11.
 *
 * Each tab shows its label under its icon since 2026-10-13. Before that the capsule was icon-only.
 * The label is also the tab's `contentDescription`, which is the name TalkBack reads.
 *
 * The tabs scroll horizontally when they do not fit (also since 2026-10-13):
 * - The capsule is as wide as its tabs. The disc keeps its size and never scrolls.
 * - When the tabs need more room than the screen has, the capsule takes the width that is left
 *   beside the disc and its tabs scroll inside it.
 * - Three tabs and the disc are 272dp wide at the default font size. That fits the narrowest phone
 *   Remna supports (320dp), so today the tabs scroll only at a very large font size.
 *
 * It floats *over* the content rather than sitting under a divider, which is why screens pad their
 * scroll content by [RemnaNavBarClearance] instead of shrinking. The caller places it — typically
 * `Modifier.align(Alignment.BottomCenter)` inside the screen's root `Box`.
 *
 * The Expo version navigates itself through `expo-router`. Here a tap is a callback, for the same
 * reason [RemnaScreenHeader] does not know the back stack. [onTabClick] gets the tab. The [active]
 * tab calls nothing, because its screen is already showing.
 */
@Composable
fun RemnaFloatingNavBar(
    active: RemnaNavTab,
    onTabClick: (RemnaNavTab) -> Unit,
    onScanClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    // The measured width of each tab, in pixels.
    val tabWidths = remember { mutableStateMapOf<RemnaNavTab, Int>() }
    ActiveTabInViewEffect(active, tabWidths, scrollState)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            // `Math.max(insets.bottom, 16) + 4` in the Expo style: navigationBarsPadding covers the
            // inset, and this is the 20dp it keeps clear even when there is none.
            .padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
    ) {
        // The group centres as a whole. The reference spreads the capsule and the button to the two
        // edges, but it has four tabs; three would still leave a hole in the middle.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    // A Row measures a child with a weight last. So the disc gets its size first,
                    // and the capsule gets at most the width that is left. `fill = false` keeps
                    // the capsule as narrow as its tabs when they fit.
                    .weight(1f, fill = false)
                    .heightIn(min = BAR_HEIGHT)
                    .dropShadow(RemnaRadii.Pill, RemnaShadows.Floating)
                    .clip(RemnaRadii.Pill)
                    .background(RemnaColors.Card)
                    // The padding is inside the scroll, so a tab scrolls up to the capsule's edge
                    // and the capsule's shape cuts it there.
                    .horizontalScroll(scrollState)
                    .padding(horizontal = CAPSULE_PADDING, vertical = CAPSULE_PADDING_VERTICAL),
            ) {
                RemnaNavTab.entries.forEach { tab ->
                    NavTab(
                        icon = tab.icon,
                        label = stringResource(tab.label),
                        active = tab == active,
                        onClick = { if (tab != active) onTabClick(tab) },
                        modifier = Modifier.onSizeChanged { tabWidths[tab] = it.width },
                    )
                }
            }
            ScanButton(onClick = onScanClick)
        }
    }
}

/**
 * Scrolls the capsule so the [active] tab shows in full. Changes nothing when all the tabs fit.
 *
 * Why: every screen draws its own bar, and a new bar starts at its first tab. Without this, a user
 * who scrolls to the last tab and taps it gets a screen whose bar hides that tab again.
 *
 * - It jumps and does not animate, so the bar of the new screen looks like the bar of the old one.
 * - It adds up [tabWidths] and does not read tab positions. A position is measured from the left,
 *   and a scroll value from the start, so positions would be wrong in a right-to-left layout.
 * - It runs again only when a size or the active tab changes, so it does not undo a scroll the
 *   user makes.
 */
@Composable
private fun ActiveTabInViewEffect(active: RemnaNavTab, tabWidths: Map<RemnaNavTab, Int>, scrollState: ScrollState) {
    val padding = with(LocalDensity.current) { CAPSULE_PADDING.roundToPx() }
    // The two edges of the active tab, measured from the start of the capsule's content.
    val tabStart = padding + RemnaNavTab.entries.take(active.ordinal).sumOf { tabWidths[it] ?: 0 }
    val tabEnd = tabStart + (tabWidths[active] ?: 0)

    LaunchedEffect(tabStart, tabEnd, scrollState.viewportSize) {
        // The tab keeps the capsule's padding on both sides, so it never touches the edge.
        val showsStart = tabStart - padding
        val showsEnd = tabEnd + padding - scrollState.viewportSize
        scrollState.scrollTo(scrollState.value.coerceIn(minOf(showsEnd, showsStart), showsStart))
    }
}

/**
 * One tab: the icon with its label under it. [TAB_HEIGHT] is Android's minimum touch target.
 *
 * The sizes are minimums. A larger system font makes the label wider and taller, and the tab and
 * the capsule grow with it.
 */
@Composable
private fun NavTab(
    icon: RemnaIconName,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val ink = if (active) RemnaColors.OnPrimarySoft else RemnaColors.Muted

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .sizeIn(minWidth = TAB_MIN_WIDTH, minHeight = TAB_HEIGHT)
            .alpha(if (pressed) PRESSED_ALPHA else 1f)
            .clip(RemnaRadii.Pill)
            .background(if (active) RemnaColors.PrimarySoft else Color.Transparent)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .semantics {
                contentDescription = label
                selected = active
            }
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        RemnaIcon(name = icon, size = 22.dp, tint = ink)
        Text(
            text = label,
            style = RemnaTextStyles.NavLabel,
            color = ink,
            maxLines = 1,
            // The tab already has this name as its `contentDescription`. With the text also in the
            // semantics tree, `onNodeWithText("Profile")` finds two nodes on the Profile screen.
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

/**
 * The screenshot action, unchanged from the pill version except that it now stands on its own.
 *
 * It keeps the indigo fill and its tinted glow. The reference app's detached button is white
 * because it opens search; this one is the thing the whole app is for.
 */
@Composable
private fun ScanButton(onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val label = stringResource(R.string.nav_scan)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(BAR_HEIGHT)
            .alpha(if (pressed) SCAN_PRESSED_ALPHA else 1f)
            .dropShadow(RemnaRadii.Pill, RemnaShadows.Fab)
            .clip(RemnaRadii.Pill)
            .background(RemnaColors.Primary)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = label },
    ) {
        RemnaIcon(name = RemnaIconName.Add, size = 26.dp, tint = RemnaColors.OnPrimary)
    }
}

private val BAR_HEIGHT = 56.dp
private val TAB_HEIGHT = 48.dp

/** Wide enough for each of the three labels at the default font size, so the tabs are equal. */
private val TAB_MIN_WIDTH = 64.dp

/** 4dp leaves the active tab's shape almost touching the capsule edge on a device. 6dp reads. */
private val CAPSULE_PADDING = 6.dp

/** [TAB_HEIGHT] plus this on both sides is [BAR_HEIGHT]. */
private val CAPSULE_PADDING_VERTICAL = 4.dp
private const val PRESSED_ALPHA = 0.8f
private const val SCAN_PRESSED_ALPHA = 0.85f

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360, heightDp = 110)
@Composable
private fun RemnaFloatingNavBarHomePreview() {
    RemnaTheme { RemnaFloatingNavBar(active = RemnaNavTab.Home, onTabClick = {}, onScanClick = {}) }
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360, heightDp = 110)
@Composable
private fun RemnaFloatingNavBarLibraryPreview() {
    RemnaTheme { RemnaFloatingNavBar(active = RemnaNavTab.Library, onTabClick = {}, onScanClick = {}) }
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360, heightDp = 110)
@Composable
private fun RemnaFloatingNavBarProfilePreview() {
    RemnaTheme { RemnaFloatingNavBar(active = RemnaNavTab.Profile, onTabClick = {}, onScanClick = {}) }
}

/** A narrow screen at Android's largest font size: the tabs do not fit, so the capsule scrolls. */
@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 320, heightDp = 130, fontScale = 2f)
@Composable
private fun RemnaFloatingNavBarScrollingPreview() {
    RemnaTheme { RemnaFloatingNavBar(active = RemnaNavTab.Profile, onTabClick = {}, onScanClick = {}) }
}
