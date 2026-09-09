package com.dong.remna.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/**
 * The indigo palette, ported value-for-value from `expo/src/constants/theme.ts`.
 *
 * [Background] sits a clear step below [Card] so surfaces read as separate layers; fields inside a
 * card use [FieldFill], which stays lighter than the page so a field never reads as a card of its
 * own. Those two sentences are the design's own comment and are the reason the three greys are so
 * close together — do not collapse them.
 *
 * Nothing here is invented. If a screen needs a colour this object does not have, that is a
 * question for the user, not a value to pick.
 */
object RemnaColors {
    val Background = Color(0xFFE9ECF6)
    val Card = Color(0xFFFFFFFF)
    val SurfaceTonal = Color(0xFFDDE1EF)
    val FieldFill = Color(0xFFF2F4FB)

    val Heading = Color(0xFF1A1C22)
    val Body = Color(0xFF3E4149)
    val Muted = Color(0xFF63666E)
    val IconMuted = Color(0xFF9A9DA8)

    val Primary = Color(0xFF40468F)
    val PrimaryInk = Color(0xFF2B3273)
    val PrimarySoft = Color(0xFFDEE1FF)
    val OnPrimarySoft = Color(0xFF131A45)

    val Error = Color(0xFFB3261E)
    val ErrorSoft = Color(0xFFF9DEDC)
    val Success = Color(0xFF0F4C52)
    val SuccessSoft = Color(0xFFD5EDEF)
    val Warning = Color(0xFF7A5900)
    val WarningSoft = Color(0xFFFFF0C2)
    val WarningRing = Color(0xFFC79A00)
    val WarningFill = Color(0xFFFFF9E8)

    val Outline = Color(0xFFC6CAD9)
    val Divider = Color(0xFFEDEFF6)

    /** The label on a filled button and the glyph in the nav bar's action. Literal in the Expo UI. */
    val OnPrimary = Color(0xFFFFFFFF)

    /**
     * The fill behind a field that failed validation.
     *
     * Written literally as `#FEF4F3` in `form-field.tsx`'s `fieldTone`, not drawn from the palette
     * — it is a fifth error tint between [ErrorSoft] and white. Kept as it is rather than
     * substituted, because substituting it would change how a rejected field looks.
     */
    val ErrorFieldFill = Color(0xFFFEF4F3)

    /**
     * The supporting line under the Home hero's headline.
     *
     * Also literal in the Expo source (`home-screen.tsx`, `#4C5170`) rather than a token: it is a
     * step between [Muted] and [OnPrimarySoft] chosen to sit on [PrimarySoft].
     */
    val OnPrimarySoftMuted = Color(0xFF4C5170)
}
