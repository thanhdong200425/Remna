package com.dong.remna.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

/**
 * The shadow presets from `expo/src/constants/theme.ts`, as Compose [Shadow]s.
 *
 * They are expressed with `Modifier.dropShadow(shape, shadow)` rather than `Modifier.shadow(
 * elevation)` because the source is a CSS `box-shadow`, and `dropShadow` takes the same three
 * numbers a `box-shadow` does — offset, blur radius, colour — where `shadow(elevation)` takes one
 * number and derives the rest from Material's light model. Translating four hand-tuned box-shadows
 * into single elevations would be a guess in a way this is not.
 *
 * It is still not pixel-identical. CSS defines its blur radius as twice the Gaussian sigma and
 * Compose's `radius` is applied by the platform's own blur, so PLAN.md's instruction stands:
 * **match these visually against the running Expo app** rather than trusting the numbers. Nothing
 * downstream has to change when they are retuned — every caller names a preset.
 */
object RemnaShadows {
    /** `rgba(19, 22, 40, …)` — the ink the shadows are tinted with, except [Fab] and [Button]. */
    private val ShadowInk = Color(0xFF131628)

    /** `0 2px 10px rgba(19, 22, 40, 0.06)` — cards and list rows. */
    val Card = Shadow(
        radius = 10.dp,
        color = ShadowInk.copy(alpha = 0.06f),
        offset = DpOffset(0.dp, 2.dp),
    )

    /** `0 1px 3px rgba(19, 22, 40, 0.12)` — the circular header chips. */
    val Chip = Shadow(
        radius = 3.dp,
        color = ShadowInk.copy(alpha = 0.12f),
        offset = DpOffset(0.dp, 1.dp),
    )

    /** `0 10px 30px rgba(19, 22, 40, 0.16)` — the floating nav bar. */
    val Floating = Shadow(
        radius = 30.dp,
        color = ShadowInk.copy(alpha = 0.16f),
        offset = DpOffset(0.dp, 10.dp),
    )

    /**
     * `0 6px 16px` in [RemnaColors.Primary] at 0.38 — the nav bar's action button.
     *
     * Tinted with [RemnaColors.Primary] rather than the ink, so the blue disc glows rather than
     * casting a grey shadow. That is the design's choice, not a rounding of the other three.
     */
    val Fab = Shadow(
        radius = 16.dp,
        color = RemnaColors.Primary.copy(alpha = 0.38f),
        offset = DpOffset(0.dp, 6.dp),
    )

    /**
     * `0 6px 16px` in [RemnaColors.Primary] at 0.28 — the filled button.
     *
     * The same idea as [Fab], with a lower alpha so a full-width button does not glow too much.
     */
    val Button = Shadow(
        radius = 16.dp,
        color = RemnaColors.Primary.copy(alpha = 0.28f),
        offset = DpOffset(0.dp, 6.dp),
    )
}
