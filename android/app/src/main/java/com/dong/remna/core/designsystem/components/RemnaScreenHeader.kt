package com.dong.remna.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dong.remna.R
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaTextStyles
import com.dong.remna.core.designsystem.theme.RemnaTheme

/** The optional right-hand action in a [RemnaScreenHeader]. */
data class RemnaHeaderAction(val icon: RemnaIconName, val label: String, val onClick: () -> Unit)

/** What the left-hand chip does, or that there is none. Port of `screen-header.tsx`'s `leading`. */
enum class RemnaHeaderLeading {
    Back,
    Close,
    None,
}

/**
 * Circular chips on the left and right, title centred underneath. Port of
 * `expo/src/components/ui/screen-header.tsx`.
 *
 * The right slot keeps its 44dp width when empty so the title stays optically centred — an empty
 * [Box], exactly as the Expo component renders an empty `View`.
 *
 * The Expo version reaches for `expo-router` itself when no handler is given (`router.back()`, else
 * `router.replace("/")`). That is not ported: navigation belongs to the screen, and a design-system
 * component that knows the back stack cannot be previewed or tested on its own. [onLeadingClick] is
 * therefore required whenever there is a leading chip.
 */
@Composable
fun RemnaScreenHeader(
    modifier: Modifier = Modifier,
    title: String? = null,
    leading: RemnaHeaderLeading = RemnaHeaderLeading.Back,
    onLeadingClick: (() -> Unit)? = null,
    action: RemnaHeaderAction? = null,
) {
    Column(modifier = modifier.fillMaxWidth().statusBarsPadding()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(horizontal = 16.dp),
        ) {
            if (leading != RemnaHeaderLeading.None && onLeadingClick != null) {
                RemnaIconButton(
                    icon = if (leading == RemnaHeaderLeading.Close) RemnaIconName.Close else RemnaIconName.Back,
                    label = stringResource(
                        if (leading == RemnaHeaderLeading.Close) R.string.header_close else R.string.header_back,
                    ),
                    onClick = onLeadingClick,
                )
            } else {
                Box(Modifier.size(44.dp))
            }

            if (action != null) {
                RemnaIconButton(icon = action.icon, label = action.label, onClick = action.onClick)
            } else {
                Box(Modifier.size(44.dp))
            }
        }
        if (title != null) {
            Text(
                text = title,
                style = RemnaTextStyles.ScreenTitle,
                color = RemnaColors.Heading,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 10.dp),
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9ECF6, widthDp = 360)
@Composable
private fun RemnaScreenHeaderPreview() {
    RemnaTheme {
        RemnaScreenHeader(
            title = "Review this event",
            onLeadingClick = {},
            action = RemnaHeaderAction(icon = RemnaIconName.Trash, label = "Delete", onClick = {}),
        )
    }
}
