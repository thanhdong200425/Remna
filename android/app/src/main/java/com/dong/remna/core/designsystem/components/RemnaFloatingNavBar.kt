package com.dong.remna.core.designsystem.components

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.dong.remna.R
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaShadows
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlin.math.roundToInt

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
 * on top of the last row. The 72dp pill plus the 20dp under it plus a 16dp gap.
 *
 * A larger system font makes the pill a little taller (see [RemnaFloatingNavBar]). The gap gets
 * smaller by the same amount: 4dp at Android's "Large" text setting.
 */
val RemnaNavBarClearance: Dp = 108.dp

/**
 * The glass bar that floats over Home, Library and Profile: a pill with the three tabs, and the
 * screenshot action as its own round button beside it.
 *
 * The behaviour and the glass style are copied from `MoneeBottomBar` in the Monee app (the user
 * asked for both on 2026-10-13). The colours are Remnas colours. `android/PLAN.md` has the list
 * of what is the same and what is not.
 *
 * ### Tabs
 *
 * - Only the active tab shows its label. It is [SELECTED_WEIGHT] times as wide as the other tabs,
 *   it has a filled shape behind it, and its icon moves up to make room for the label.
 * - A tap on another tab animates all of that. So there must be **one** bar that stays on screen
 *   while the tab changes: `RemnaNavDisplay` draws it above the screens. A screen does not draw
 *   its own bar.
 * - Every tab has its label as `contentDescription`, so TalkBack reads the same name for a tab
 *   with a visible label and a tab without one.
 * - [onTabClick] gets the tab. The [active] tab calls nothing, because its screen is showing.
 *
 * ### Scroll
 *
 * The pill is as wide as its tabs, and the pill and the button are centred as one group. When the
 * tabs need more room than the screen has, the pill takes the width that is left beside the
 * button and the tabs scroll inside it. The button never scrolls. Three tabs and the button are
 * 280dp wide, which fits the narrowest phone Remnas supports (320dp), so the tabs scroll only
 * when a tab is added later.
 *
 * ### Blur
 *
 * [hazeState] must be the state that the content behind the bar registers with `hazeSource`. Haze
 * blurs that content by 20dp on API 31 and newer. Older versions have no `RenderEffect`, so Haze
 * draws [GlassFallback] with no blur. With a null state (previews, tests) the bar draws
 * [GlassFallback] itself.
 *
 * ### Frame cost
 *
 * - One blur covers both the pill and the button. Haze draws the screen behind every effect again
 *   on each frame, so two effects cost two passes.
 * - The tab animation reads its values in the layout and draw phases, so a tab change does not
 *   recompose the tabs on every frame.
 * - The active tab has no `dropShadow`. That modifier builds a blurred bitmap for each new size,
 *   and the tab changes size on every frame of the animation.
 */
@Composable
fun RemnaFloatingNavBar(
    active: RemnaNavTab,
    onTabClick: (RemnaNavTab) -> Unit,
    onScanClick: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
) {
    val scrollState = rememberScrollState()
    ActiveTabInViewEffect(active, scrollState)
    // The label's line height is in sp, so a larger system font makes the pill taller.
    val pillHeight = with(LocalDensity.current) { PillBaseHeight + LabelLineHeight.toDp() }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            // `Math.max(insets.bottom, 16) + 4` in the Expo style: navigationBarsPadding covers the
            // inset, and this is the 20dp it keeps clear even when there is none.
            .padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
    ) {
        Box {
            // Drawn first, so the pill and the button draw their rims and highlights on top of it.
            Box(Modifier.matchParentSize().glassBackdrop(hazeState))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(BarGap),
            ) {
                TabPill(
                    active = active,
                    onTabClick = onTabClick,
                    modifier = Modifier
                        // A Row measures a child with a weight last. So the button gets its size
                        // first, and the pill gets at most the width that is left. `fill = false`
                        // keeps the pill as narrow as its tabs when they fit.
                        .weight(1f, fill = false)
                        .height(pillHeight)
                        .glassFinish(PillShape)
                        .clip(PillShape)
                        // The padding is inside the scroll, so a tab scrolls up to the pill's edge
                        // and the pill's shape cuts it there.
                        .horizontalScroll(scrollState)
                        .padding(PillPadding),
                )
                ScanButton(onClick = onScanClick)
            }
        }
    }
}

/**
 * Scrolls the pill so the [active] tab shows in full. Changes nothing when all the tabs fit.
 *
 * It uses the sizes the tabs have after the animation, so it does not wait for the animation and
 * does not read a tab position. It runs again only when the active tab or the pill's width
 * changes, so it does not undo a scroll the user makes.
 */
@Composable
private fun ActiveTabInViewEffect(active: RemnaNavTab, scrollState: ScrollState) {
    val density = LocalDensity.current
    LaunchedEffect(active, scrollState.viewportSize, density) {
        with(density) {
            val padding = PillPadding.roundToPx()
            // The two edges of the active tab, measured from the start of the pill's content.
            val tabStart = padding + active.ordinal * (TabWidth + TabGap).roundToPx()
            val tabEnd = tabStart + (TabWidth * SELECTED_WEIGHT).roundToPx()
            // The tab keeps the pill's padding on both sides, so it never touches the edge.
            val showsStart = tabStart - padding
            val showsEnd = tabEnd + padding - scrollState.viewportSize
            scrollState.animateScrollTo(scrollState.value.coerceIn(minOf(showsEnd, showsStart), showsStart))
        }
    }
}

/**
 * The tabs. The active tab is [SELECTED_WEIGHT] times as wide as the others.
 *
 * A custom layout and not `Row` + `Modifier.weight`: `weight` takes a plain Float, so an animated
 * weight recomposes every tab on every frame. Here the measure block reads the animated values, so
 * a frame only runs layout again.
 */
@Composable
private fun TabPill(active: RemnaNavTab, onTabClick: (RemnaNavTab) -> Unit, modifier: Modifier) {
    val tabs = RemnaNavTab.entries
    // Compose scales every animation by the system animator duration. So "Remove animations" in the
    // accessibility settings turns all of these into jumps with no extra code.
    val weights = tabs.map { tab ->
        animateFloatAsState(
            targetValue = if (tab == active) SELECTED_WEIGHT else 1f,
            animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
            label = "tabWeight",
        )
    }

    Layout(
        content = {
            tabs.forEach { tab ->
                NavTab(tab = tab, selected = tab == active, onClick = { if (tab != active) onTabClick(tab) })
            }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val gap = TabGap.roundToPx()
        // The tabs always share this width, also while the spring moves past its end value. So
        // the pill does not change size during the animation.
        val tabsWidth = (TabWidth * (tabs.size - 1 + SELECTED_WEIGHT)).roundToPx()
        val total = weights.sumOf { it.value.toDouble() }.toFloat()
        val height = constraints.maxHeight
        var left = tabsWidth
        val placeables = measurables.mapIndexed { index, measurable ->
            // The last tab takes what is left, so rounding never changes the sum.
            val width = if (index == measurables.lastIndex) {
                left
            } else {
                (tabsWidth * weights[index].value / total).roundToInt().coerceIn(0, left)
            }
            left -= width
            measurable.measure(Constraints.fixed(width, height))
        }
        layout(tabsWidth + gap * (placeables.size - 1), height) {
            var x = 0
            placeables.forEach { placeable ->
                placeable.placeRelative(x, 0)
                x += placeable.width + gap
            }
        }
    }
}

@Composable
private fun NavTab(tab: RemnaNavTab, selected: Boolean, onClick: () -> Unit) {
    // 0 = not selected, 1 = selected. The fill, the rim and the shadow follow this one value, and
    // each one reads it in the draw or layer phase.
    val selection = animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(250),
        label = "tabSelection",
    )
    // The same 0 to 1, with a spring that goes a little past 1 and comes back.
    val lift = animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
        label = "tabIconLift",
    )
    val label = stringResource(tab.label)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            // A platform shadow: the render thread draws it, so a new size on each frame costs no
            // bitmap.
            .graphicsLayer {
                shape = TabShape
                shadowElevation = SelectedTabElevation.toPx() * selection.value
            }
            .drawWithCache {
                val outline = TabShape.createOutline(size, layoutDirection, this)
                val rim = Stroke(width = 1.dp.toPx())
                onDrawBehind {
                    val alpha = selection.value
                    if (alpha > 0f) {
                        drawOutline(outline, SelectedTabFill, alpha = alpha)
                        drawOutline(outline, SelectedTabRim, alpha = alpha, style = rim)
                    }
                }
            }
            // No ripple: the fill that appears is the press feedback, and a ripple would draw over
            // the glass highlight.
            .selectable(
                selected = selected,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            // A tab that is not active shows only an icon, so its name must be in the semantics.
            // Clearing the children stops TalkBack from reading the visible label a second time.
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Tab
                this.selected = selected
            },
    ) {
        RemnaIcon(
            name = tab.icon,
            size = IconSize,
            tint = TabContent,
            // `offset` with a lambda reads the value in the layout phase.
            modifier = Modifier.offset { IntOffset(0, -(iconLift() * lift.value).roundToInt()) },
        )
        AnimatedVisibility(
            visible = selected,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 6.dp, end = 6.dp, bottom = LabelBottomPadding),
            enter = fadeIn(tween(200, delayMillis = 70)) +
                slideInVertically(tween(200, delayMillis = 70)) { it / 2 },
            exit = fadeOut(tween(120)),
        ) {
            Text(
                text = label,
                style = RemnaTextStyles.NavLabel,
                color = TabContent,
                textAlign = TextAlign.Center,
                maxLines = 1,
                // The tab has a fixed width. A very large font cuts the label with "…" and does
                // not cut a letter in half.
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * How far the icon of the active tab moves up, in pixels: half of the label's height plus 2dp.
 * That is 9dp at the default font size. With it the icon and the label sit as one centred group.
 */
private fun Density.iconLift(): Float = 2.dp.toPx() + LabelLineHeight.toPx() / 2

/**
 * The screenshot action: a glass ring with the filled disc inside it.
 *
 * The disc keeps [RemnaColors.Primary], as before the glass bar. It is the action the whole app
 * is for.
 */
@Composable
private fun ScanButton(onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val label = stringResource(R.string.nav_scan)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(ScanSize)
            .glassFinish(CircleShape)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = label },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(ScanDiscSize)
                .alpha(if (pressed) SCAN_PRESSED_ALPHA else 1f)
                .background(RemnaColors.Primary, CircleShape)
                .innerShadow(CircleShape, topLine(0.45f)),
        ) {
            RemnaIcon(name = RemnaIconName.Add, size = 26.dp, tint = RemnaColors.OnPrimary)
        }
    }
}

/**
 * The shadow and the blurred, tinted backdrop behind the pill and the button, drawn as one shape
 * ([GlassBarShape]) so Haze runs one blur for both.
 *
 * The shadows are here and not on the pill and the button. A drop shadow also fills the inside of
 * its shape, so it must draw before the backdrop, or it makes the glass darker.
 */
@OptIn(ExperimentalHazeApi::class)
private fun Modifier.glassBackdrop(hazeState: HazeState?): Modifier = this
    .dropShadow(GlassBarShape, RemnaShadows.Floating)
    .dropShadow(GlassBarShape, GlassShadowNear)
    .clip(GlassBarShape)
    .then(
        if (hazeState != null) {
            // A third of the resolution: a 20dp blur looks the same, and the GPU does a ninth of
            // the work.
            Modifier.hazeEffect(hazeState, GlassHazeStyle) { inputScale = HazeInputScale.Auto }
        } else {
            Modifier.background(GlassFallback)
        },
    )

/**
 * The parts of the glass drawn over the backdrop: a glow at the bottom, a vertical sheen, a 1dp
 * rim and the inner lines at the top and the bottom. The pill and the button change size only
 * with the system font, so each shadow bitmap is built once.
 */
private fun Modifier.glassFinish(shape: Shape): Modifier = this
    .innerShadow(shape, BottomGlow)
    .drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        onDrawBehind { drawOutline(outline, GlassSheen) }
    }
    .innerShadow(shape, topLine(0.55f))
    .innerShadow(shape, BottomLine)
    .border(1.dp, GlassRim, shape)

/**
 * The pill and the button as one outline, for the shared backdrop. It copies the layout of the
 * row in [RemnaFloatingNavBar]: the pill fills the height and the width that is left, and the
 * button is a circle of [ScanSize] at the end, centred vertically. The end is the left side in a
 * right-to-left layout.
 */
private object GlassBarShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val scan = with(density) { ScanSize.toPx() }
        val gap = with(density) { BarGap.toPx() }
        val radius = with(density) { PillRadius.toPx() }
        val pillWidth = (size.width - scan - gap).coerceAtLeast(0f)
        val ltr = layoutDirection == LayoutDirection.Ltr
        val pillLeft = if (ltr) 0f else scan + gap
        val scanLeft = if (ltr) pillWidth + gap else 0f
        val scanTop = (size.height - scan) / 2f
        val path = Path().apply {
            addRoundRect(
                RoundRect(
                    left = pillLeft,
                    top = 0f,
                    right = pillLeft + pillWidth,
                    bottom = size.height,
                    cornerRadius = CornerRadius(radius),
                ),
            )
            addOval(Rect(scanLeft, scanTop, scanLeft + scan, scanTop + scan))
        }
        return Outline.Generic(path)
    }
}

/** Monee has 2.2. With 2 the bar of three 48dp tabs still fits a 320dp phone. */
private const val SELECTED_WEIGHT = 2f
private const val SCAN_PRESSED_ALPHA = 0.85f

private val BarGap = 10.dp
private val PillPadding = 6.dp
private val PillRadius = 34.dp
private val PillShape = RoundedCornerShape(PillRadius)
private val ScanSize = 62.dp
private val ScanDiscSize = 50.dp
private val TabGap = 2.dp
private val TabShape = RoundedCornerShape(28.dp)
private val IconSize = 24.dp
private val LabelBottomPadding = 7.dp

/**
 * A tab that is not active. 48dp is Android's minimum touch target. Monee's bar has 46dp here on
 * a 412dp phone.
 */
private val TabWidth = 48.dp

private val LabelLineHeight = RemnaTextStyles.NavLabel.lineHeight

/**
 * The pill's height without the label's line: the 6dp padding twice, 9dp above the icon, the 24dp
 * icon, 6dp under it, and 7dp under the label. With the 14sp line the pill is 72dp, as in Monee.
 */
private val PillBaseHeight = 58.dp

/**
 * Monee's source design has `0 2px 8px` black 18% here. A platform elevation shadow is the
 * closest match that stays cheap while the tab changes size.
 */
private val SelectedTabElevation = 3.dp

/** The top highlight of the active tab: a 1dp rim that is bright at the top and gone by mid-height. */
private val SelectedTabRim = Brush.verticalGradient(
    0.00f to Color.White.copy(alpha = 0.60f),
    0.35f to Color.Transparent,
)

// The colours: navy glass with a blue active tab. The user picked this look on 2026-10-13 from
// four pictures of the real bar (the other three: a white active tab, and white glass with a blue
// or a light blue tab).

/** The fill of the active tab. Monee has its yellow here. */
private val SelectedTabFill = RemnaColors.Primary

/** The icons and the label. White on the navy glass and white on the blue tab, so it never changes. */
private val TabContent = RemnaColors.OnPrimary

/** Navy at 45% over the blurred screen. Monee has its olive at 45%. */
private val GlassTint = RemnaColors.OnPrimarySoft.copy(alpha = 0.45f)

/** With no blur the screen behind stays sharp, so the tint must hide more of it. */
private val GlassFallback = RemnaColors.OnPrimarySoft.copy(alpha = 0.72f)

private val GlassRim = Color.White.copy(alpha = 0.38f)

private val GlassHazeStyle = HazeStyle(
    backgroundColor = RemnaColors.Background,
    tints = listOf(HazeTint(GlassTint)),
    blurRadius = 20.dp,
    noiseFactor = 0f,
    fallbackTint = HazeTint(GlassFallback),
)

/** The bright area at the top of the glass and the faint light at its bottom edge. */
private val GlassSheen = Brush.verticalGradient(
    0.00f to Color.White.copy(alpha = 0.34f),
    0.42f to Color.White.copy(alpha = 0.06f),
    0.60f to Color.Transparent,
    1.00f to Color.White.copy(alpha = 0.10f),
)

private val GlassShadowNear = Shadow(radius = 3.dp, offset = DpOffset(0.dp, 1.dp), alpha = 0.12f)

/** A soft white light inside the bottom edge of the glass. */
private val BottomGlow = Shadow(
    radius = 18.dp,
    color = Color.White,
    offset = DpOffset(0.dp, (-10).dp),
    alpha = 0.35f,
)

/** A 1dp light line along the inside top edge. */
private fun topLine(alpha: Float) = Shadow(
    radius = 1.dp,
    color = Color.White,
    offset = DpOffset(0.dp, 1.dp),
    alpha = alpha,
)

private val BottomLine = Shadow(
    radius = 1.dp,
    color = Color.White,
    offset = DpOffset(0.dp, (-1).dp),
    alpha = 0.12f,
)

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360, heightDp = 130)
@Composable
private fun RemnaFloatingNavBarHomePreview() {
    RemnaTheme { RemnaFloatingNavBar(active = RemnaNavTab.Home, onTabClick = {}, onScanClick = {}) }
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360, heightDp = 130)
@Composable
private fun RemnaFloatingNavBarLibraryPreview() {
    RemnaTheme { RemnaFloatingNavBar(active = RemnaNavTab.Library, onTabClick = {}, onScanClick = {}) }
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360, heightDp = 130)
@Composable
private fun RemnaFloatingNavBarProfilePreview() {
    RemnaTheme { RemnaFloatingNavBar(active = RemnaNavTab.Profile, onTabClick = {}, onScanClick = {}) }
}

/** A screen narrower than the bar: the tabs do not fit, so the pill scrolls. */
@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 240, heightDp = 130)
@Composable
private fun RemnaFloatingNavBarScrollingPreview() {
    RemnaTheme { RemnaFloatingNavBar(active = RemnaNavTab.Profile, onTabClick = {}, onScanClick = {}) }
}
