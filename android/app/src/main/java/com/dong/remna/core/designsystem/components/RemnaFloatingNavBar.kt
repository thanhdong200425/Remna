package com.dong.remna.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme

/** Which of the two tabs is showing. Port of `floating-nav-bar.tsx`'s `active`. */
enum class RemnaNavTab {
    Home,
    Library,
}

/**
 * How much room a screen must leave at the bottom of its scrolling content so the bar does not sit
 * on top of the last row. `NAV_BAR_CLEARANCE` in the Expo component.
 */
val RemnaNavBarClearance: Dp = 108.dp

/**
 * The pill that floats over Home and Library: two tabs with the screenshot action between them.
 * Port of `expo/src/components/floating-nav-bar.tsx`.
 *
 * It floats *over* the content rather than sitting under a divider, which is why screens pad their
 * scroll content by [RemnaNavBarClearance] instead of shrinking. The caller places it — typically
 * `Modifier.align(Alignment.BottomCenter)` inside the screen's root `Box`.
 *
 * The Expo version navigates itself through `expo-router`. Here both tabs are callbacks, for the
 * same reason [RemnaScreenHeader] does not know the back stack.
 */
@Composable
fun RemnaFloatingNavBar(
    active: RemnaNavTab,
    onHomeClick: () -> Unit,
    onLibraryClick: () -> Unit,
    onScanClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scanInteraction = remember { MutableInteractionSource() }
    val scanPressed by scanInteraction.collectIsPressedAsState()
    val scanLabel = stringResource(R.string.nav_scan)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            // `Math.max(insets.bottom, 16) + 4` in the Expo style: navigationBarsPadding covers the
            // inset, and this is the 20dp it keeps clear even when there is none.
            .padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .dropShadow(RemnaRadii.Pill, RemnaShadows.Floating)
                .clip(RemnaRadii.Pill)
                .background(RemnaColors.Card)
                .padding(horizontal = 8.dp),
        ) {
            NavItem(
                icon = RemnaIconName.Home,
                label = stringResource(R.string.nav_home),
                active = active == RemnaNavTab.Home,
                onClick = onHomeClick,
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .alpha(if (scanPressed) SCAN_PRESSED_ALPHA else 1f)
                    .dropShadow(RemnaRadii.Pill, RemnaShadows.Fab)
                    .clip(RemnaRadii.Pill)
                    .background(RemnaColors.Primary)
                    .clickable(
                        interactionSource = scanInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = onScanClick,
                    )
                    .semantics { contentDescription = scanLabel },
            ) {
                RemnaIcon(name = RemnaIconName.Add, size = 26.dp, tint = RemnaColors.OnPrimary)
            }
            NavItem(
                icon = RemnaIconName.Library,
                label = stringResource(R.string.nav_library),
                active = active == RemnaNavTab.Library,
                onClick = onLibraryClick,
            )
        }
    }
}

@Composable
private fun RowScope.NavItem(icon: RemnaIconName, label: String, active: Boolean, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val ink = if (active) RemnaColors.OnPrimarySoft else RemnaColors.Muted

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        modifier = Modifier
            .weight(1f)
            .height(52.dp)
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
        RemnaIcon(name = icon, size = 23.dp, tint = ink)
        Text(text = label, style = RemnaTextStyles.NavLabel, color = ink)
    }
}

private const val PRESSED_ALPHA = 0.8f
private const val SCAN_PRESSED_ALPHA = 0.85f

@Preview(showBackground = true, backgroundColor = 0xFFE9ECF6, widthDp = 360, heightDp = 120)
@Composable
private fun RemnaFloatingNavBarPreview() {
    RemnaTheme {
        RemnaFloatingNavBar(
            active = RemnaNavTab.Home,
            onHomeClick = {},
            onLibraryClick = {},
            onScanClick = {},
        )
    }
}
