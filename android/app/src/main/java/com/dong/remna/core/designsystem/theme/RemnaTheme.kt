package com.dong.remna.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

/**
 * The Harbor Blue palette over a Material 3 [lightColorScheme].
 *
 * **Material You dynamic colour is deliberately not used.** On Android 12+ it would repaint the
 * blue with the user's wallpaper palette, and the Harbor Blue palette is the product's identity
 * (`android/CLAUDE.md` → Design). There is no `dynamicLightColorScheme` call here and there should
 * not be one.
 *
 * **There is no dark scheme, and its absence is a decision rather than an oversight.** The Expo
 * app's `app.json` claims `userInterfaceStyle: "automatic"`, but `constants/theme.ts` only ever
 * defined a light palette, so the shipping app is light-only in practice. Add a dark scheme when
 * the user defines the palette; do not invent dark colours to fill the gap.
 */
private val RemnaLightColorScheme = lightColorScheme(
    primary = RemnaColors.Primary,
    onPrimary = RemnaColors.OnPrimary,
    primaryContainer = RemnaColors.PrimarySoft,
    onPrimaryContainer = RemnaColors.OnPrimarySoft,
    background = RemnaColors.Background,
    onBackground = RemnaColors.Heading,
    surface = RemnaColors.Card,
    onSurface = RemnaColors.Heading,
    surfaceVariant = RemnaColors.SurfaceTonal,
    onSurfaceVariant = RemnaColors.Muted,
    outline = RemnaColors.Outline,
    outlineVariant = RemnaColors.Divider,
    error = RemnaColors.Error,
    errorContainer = RemnaColors.ErrorSoft,
)

@Composable
fun RemnaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RemnaLightColorScheme,
        typography = RemnaTypography,
        content = content,
    )
}
