package com.dong.remna.support

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.then
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.dong.remna.core.designsystem.theme.RemnaTheme

/**
 * The size and font-scale profiles every screen test runs against.
 *
 * This is the part a device run cannot cover. One phone tests one width at one font size, and the
 * two things that break a Compose layout are a narrower screen and a larger system font.
 *
 * Only sizes **smaller** than the emulator window are forced. A forced size larger than the window
 * is clipped by the window itself, so the test would fail for a reason that has nothing to do with
 * the layout.
 */
object Screen {
    /** The narrowest width Remna supports: a small phone, or a large display-size setting. */
    val Compact = DpSize(320.dp, 640.dp)

    /** A Pixel-shaped phone, which is what the previews and the device runs use. */
    val Default = DpSize(412.dp, 915.dp)
}

/** Android's "Large" text setting. The one that breaks fixed-height rows and action bars. */
const val LARGE_FONT_SCALE = 1.3f

/**
 * Renders [content] inside [RemnaTheme] at a chosen size and font scale.
 *
 * Every screen test goes through this, so a test that passes says the screen works at that size —
 * not merely that it composed.
 *
 * The locale is English unless a test asks for another one. Most tests check English texts, and
 * the device can be in Vietnamese since the app has a Vietnamese version (2026-11-19).
 *
 * @param locale a BCP-47 tag, for example "vi" for a test of the Vietnamese texts.
 */
fun ComposeContentTestRule.setRemnaContent(
    size: DpSize = Screen.Default,
    fontScale: Float = 1f,
    locale: String = "en",
    content: @Composable () -> Unit,
) = setContent {
    DeviceConfigurationOverride(
        DeviceConfigurationOverride.ForcedSize(size) then
            DeviceConfigurationOverride.FontScale(fontScale) then
            DeviceConfigurationOverride.Locales(LocaleList(locale)),
    ) {
        RemnaTheme { content() }
    }
}
