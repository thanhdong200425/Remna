package com.dong.remna.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dong.remna.R
import com.dong.remna.core.designsystem.theme.RemnaColors
import com.dong.remna.core.designsystem.theme.RemnaTheme

/**
 * Screens name icons by role, never by glyph, so the underlying set can be swapped without touching
 * a screen. Direct port of `IconName` in `expo/src/components/ui/icon.tsx`.
 */
enum class RemnaIconName {
    Home,
    Library,
    Profile,
    Add,
    Image,
    Calendar,
    Word,
    Clock,
    Pin,
    Bell,
    Notes,
    Search,
    Sparkle,
    Check,
    Alert,

    // The info toast. Icons.Outlined.Info is in material-icons-core.
    Info,
    Trash,
    Back,
    Close,
    More,
    Chevron,
    ChevronDown,
    ChevronUp,
    External,
    Resume,
    Timezone,
    Lock,
    Visibility,
    VisibilityOff,

    // Added for onboarding: the share guide's drawn share menu, and the arrow on the intro's
    // list of apps. Not in the Expo icon set.
    Share,
    Forward,

    // Added for the screen of a saved contact (step 3): one icon per phone row and email row.
    Phone,
    Mail,
}

/**
 * An icon, always decorative.
 *
 * `contentDescription` is null on purpose and there is no parameter to set it, mirroring the Expo
 * component, which hides the glyph from the accessibility tree entirely: every icon in this app
 * sits inside a labelled parent — a button, a row, a badge — and announcing it separately would
 * read the meaning twice.
 *
 * The Expo app draws these from `MaterialCommunityIcons`. Here, twenty of the twenty-eight resolve
 * to a Material icon in `material-icons-core`; the rest are vector drawables in `res/drawable`,
 * because `material-icons-extended` is not on the dependency allowlist. **Six glyphs are therefore
 * near-equivalents rather than the same drawing** — Sparkle is a five-pointed star where the Expo
 * app uses a four-pointed one, Word is a closed book where it uses an open one — and they want a
 * look on a device before this is called done.
 */
@Composable
fun RemnaIcon(name: RemnaIconName, modifier: Modifier = Modifier, size: Dp = 24.dp, tint: Color = RemnaColors.Heading) {
    Icon(
        painter = glyphOf(name),
        contentDescription = null,
        tint = tint,
        modifier = modifier.size(size),
    )
}

@Composable
private fun glyphOf(name: RemnaIconName): Painter = when (name) {
    RemnaIconName.Home -> rememberVectorPainter(Icons.Outlined.Home)
    RemnaIconName.Library -> rememberVectorPainter(Icons.AutoMirrored.Outlined.List)
    RemnaIconName.Profile -> rememberVectorPainter(Icons.Outlined.Person)
    RemnaIconName.Add -> rememberVectorPainter(Icons.Outlined.Add)
    RemnaIconName.Image -> painterResource(R.drawable.ic_image)
    RemnaIconName.Calendar -> rememberVectorPainter(Icons.Outlined.DateRange)
    RemnaIconName.Word -> painterResource(R.drawable.ic_book)
    RemnaIconName.Clock -> painterResource(R.drawable.ic_clock)
    RemnaIconName.Pin -> rememberVectorPainter(Icons.Outlined.LocationOn)
    RemnaIconName.Bell -> rememberVectorPainter(Icons.Outlined.Notifications)
    RemnaIconName.Notes -> painterResource(R.drawable.ic_notes)
    RemnaIconName.Search -> rememberVectorPainter(Icons.Outlined.Search)
    RemnaIconName.Sparkle -> rememberVectorPainter(Icons.Outlined.Star)
    RemnaIconName.Check -> rememberVectorPainter(Icons.Outlined.Check)
    RemnaIconName.Alert -> rememberVectorPainter(Icons.Outlined.Warning)
    RemnaIconName.Info -> rememberVectorPainter(Icons.Outlined.Info)
    RemnaIconName.Trash -> rememberVectorPainter(Icons.Outlined.Delete)
    RemnaIconName.Back -> rememberVectorPainter(Icons.AutoMirrored.Outlined.KeyboardArrowLeft)
    RemnaIconName.Close -> rememberVectorPainter(Icons.Outlined.Close)
    RemnaIconName.More -> rememberVectorPainter(Icons.Outlined.MoreVert)
    RemnaIconName.Chevron -> rememberVectorPainter(Icons.AutoMirrored.Outlined.KeyboardArrowRight)
    RemnaIconName.ChevronDown -> rememberVectorPainter(Icons.Outlined.KeyboardArrowDown)
    RemnaIconName.ChevronUp -> rememberVectorPainter(Icons.Outlined.KeyboardArrowUp)
    RemnaIconName.External -> painterResource(R.drawable.ic_open_in_new)
    RemnaIconName.Resume -> rememberVectorPainter(Icons.Outlined.Refresh)
    RemnaIconName.Timezone -> painterResource(R.drawable.ic_globe)
    RemnaIconName.Lock -> rememberVectorPainter(Icons.Outlined.Lock)
    RemnaIconName.Visibility -> painterResource(R.drawable.ic_visibility)
    RemnaIconName.VisibilityOff -> painterResource(R.drawable.ic_visibility_off)
    RemnaIconName.Share -> rememberVectorPainter(Icons.Outlined.Share)
    RemnaIconName.Forward -> rememberVectorPainter(Icons.AutoMirrored.Outlined.ArrowForward)
    RemnaIconName.Phone -> rememberVectorPainter(Icons.Outlined.Phone)
    RemnaIconName.Mail -> rememberVectorPainter(Icons.Outlined.Email)
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun RemnaIconPreview() {
    RemnaTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RemnaIconName.entries.take(13).forEach { RemnaIcon(name = it, tint = RemnaColors.Primary) }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF3F5F8, widthDp = 360)
@Composable
private fun RemnaIconRestPreview() {
    RemnaTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RemnaIconName.entries.drop(13).forEach { RemnaIcon(name = it, tint = RemnaColors.Primary) }
        }
    }
}
