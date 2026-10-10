package com.dong.remna.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
import com.dong.remna.core.designsystem.theme.RemnaTheme

/**
 * Which of the three tabs is showing. Port of `floating-nav-bar.tsx`'s `active`.
 *
 * Profile is not in the Expo app. It was added on 2026-10-11.
 */
enum class RemnaNavTab {
    Home,
    Library,
    Profile,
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
 * The third tab, Profile, was added on 2026-10-11. The capsule stays icon-only: three 48dp tabs
 * and the disc are 224dp wide, which fits the narrowest phone Remna supports (320dp).
 *
 * The labels are still here, as `contentDescription` — TalkBack reads them, the screen does not
 * show them.
 *
 * It floats *over* the content rather than sitting under a divider, which is why screens pad their
 * scroll content by [RemnaNavBarClearance] instead of shrinking. The caller places it — typically
 * `Modifier.align(Alignment.BottomCenter)` inside the screen's root `Box`.
 *
 * The Expo version navigates itself through `expo-router`. Here every tab is a callback, for the
 * same reason [RemnaScreenHeader] does not know the back stack.
 */
@Composable
fun RemnaFloatingNavBar(
    active: RemnaNavTab,
    onHomeClick: () -> Unit,
    onLibraryClick: () -> Unit,
    onProfileClick: () -> Unit,
    onScanClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
                    .height(BAR_HEIGHT)
                    .dropShadow(RemnaRadii.Pill, RemnaShadows.Floating)
                    .clip(RemnaRadii.Pill)
                    .background(RemnaColors.Card)
                    .padding(horizontal = CAPSULE_PADDING),
            ) {
                NavTab(
                    icon = RemnaIconName.Home,
                    label = stringResource(R.string.nav_home),
                    active = active == RemnaNavTab.Home,
                    onClick = onHomeClick,
                )
                NavTab(
                    icon = RemnaIconName.Library,
                    label = stringResource(R.string.nav_library),
                    active = active == RemnaNavTab.Library,
                    onClick = onLibraryClick,
                )
                NavTab(
                    icon = RemnaIconName.Profile,
                    label = stringResource(R.string.nav_profile),
                    active = active == RemnaNavTab.Profile,
                    onClick = onProfileClick,
                )
            }
            ScanButton(onClick = onScanClick)
        }
    }
}

/**
 * One tab. [TAB_SIZE] is Android's minimum touch target, so the icon can be small without the tap
 * area following it down.
 */
@Composable
private fun NavTab(icon: RemnaIconName, label: String, active: Boolean, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(TAB_SIZE)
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
            },
    ) {
        RemnaIcon(
            name = icon,
            size = 24.dp,
            tint = if (active) RemnaColors.OnPrimarySoft else RemnaColors.Muted,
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
private val TAB_SIZE = 48.dp

/** 4dp leaves the active tab's circle almost touching the capsule edge on a device. 6dp reads. */
private val CAPSULE_PADDING = 6.dp
private const val PRESSED_ALPHA = 0.8f
private const val SCAN_PRESSED_ALPHA = 0.85f

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360, heightDp = 110)
@Composable
private fun RemnaFloatingNavBarHomePreview() {
    RemnaTheme {
        RemnaFloatingNavBar(
            active = RemnaNavTab.Home,
            onHomeClick = {},
            onLibraryClick = {},
            onProfileClick = {},
            onScanClick = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360, heightDp = 110)
@Composable
private fun RemnaFloatingNavBarLibraryPreview() {
    RemnaTheme {
        RemnaFloatingNavBar(
            active = RemnaNavTab.Library,
            onHomeClick = {},
            onLibraryClick = {},
            onProfileClick = {},
            onScanClick = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360, heightDp = 110)
@Composable
private fun RemnaFloatingNavBarProfilePreview() {
    RemnaTheme {
        RemnaFloatingNavBar(
            active = RemnaNavTab.Profile,
            onHomeClick = {},
            onLibraryClick = {},
            onProfileClick = {},
            onScanClick = {},
        )
    }
}
