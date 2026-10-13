package com.dong.remna.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/**
 * The Harbor Blue palette. The user chose it on 2026-10-05. It replaces the indigo palette that
 * the Android app took from the Expo app (`expo/src/constants/theme.ts`).
 *
 * Background, Card and FieldFill are three separate steps. [Background] is the page and sits a
 * clear step below [Card], so surfaces read as separate layers. A field inside a card uses
 * [FieldFill], which stays lighter than the page, so a field never looks like a card of its own.
 * Do not merge these three colours.
 *
 * Nothing here is invented. If a screen needs a colour this object does not have, that is a
 * question for the user, not a value to pick.
 */
object RemnaColors {
    val Background = Color(0xFFF3F5F8)
    val Card = Color(0xFFFFFFFF)
    val SurfaceTonal = Color(0xFFE3E8F0)
    val FieldFill = Color(0xFFFAFBFD)

    val Heading = Color(0xFF141A26)
    val Body = Color(0xFF384152)
    val Muted = Color(0xFF5A6474)
    val IconMuted = Color(0xFF8F99AA)

    val Primary = Color(0xFF3B68AE)
    val PrimaryInk = Color(0xFF2C5293)
    val PrimarySoft = Color(0xFFE9EFF9)
    val OnPrimarySoft = Color(0xFF13294D)

    val Error = Color(0xFFB3261E)
    val ErrorSoft = Color(0xFFF9DEDC)
    val Success = Color(0xFF0F4C52)
    val SuccessSoft = Color(0xFFD5EDEF)
    val Warning = Color(0xFF7A5900)
    val WarningSoft = Color(0xFFFFF0C2)
    val WarningRing = Color(0xFFC79A00)
    val WarningFill = Color(0xFFFFF9E8)

    /**
     * The colours of the two kinds added in step 3: a soft fill and an ink on it, like
     * [PrimarySoft] with [OnPrimarySoft] for an event and [SuccessSoft] with [Success] for a word.
     * The user picked them on 2026-10-12 from three rendered sets ("moss and violet"). Both are far
     * from [Warning] and [Error], which already have a meaning in the app.
     */
    val PlaceSoft = Color(0xFFE2EFD9)
    val Place = Color(0xFF2F5220)
    val ContactSoft = Color(0xFFE9E6F7)
    val Contact = Color(0xFF36297A)

    /**
     * The colours of the two kinds added in step 4, made the same way as those of step 3. The user
     * picked them on 2026-10-12 from three rendered sets ("terracotta and plum").
     */
    val TaskSoft = Color(0xFFFBE3D6)
    val Task = Color(0xFF7A3412)
    val ReminderSoft = Color(0xFFF6E1EC)
    val Reminder = Color(0xFF6E1F4B)

    /**
     * The colours of the kind added in step 5, made the same way. The user picked them on
     * 2026-10-13 from three rendered sets ("olive"). On the page it was the set that differs most
     * from the six kinds above.
     */
    val NoteSoft = Color(0xFFEEF0C4)
    val Note = Color(0xFF454A0C)

    val Outline = Color(0xFFC8CFDB)
    val Divider = Color(0xFFEAEEF3)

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
     * A supporting line on [PrimarySoft]: the lead of the Preview and Choose word screens. It was
     * also the line under the headline of Home's card until 2026-10-13.
     *
     * Also literal in the Expo source (`home-screen.tsx`) rather than a token: it is a step
     * between [Muted] and [OnPrimarySoft] chosen to sit on [PrimarySoft]. The value is now the
     * Harbor Blue one.
     */
    val OnPrimarySoftMuted = Color(0xFF485A78)
}
