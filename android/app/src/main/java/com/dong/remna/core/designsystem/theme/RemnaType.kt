package com.dong.remna.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Text styles, taken from the inline styles in `expo/src/components/ui/` and
 * `expo/src/components/home-screen.tsx`.
 *
 * There is no font file to port: the Expo app never sets `fontFamily`, so every string it draws is
 * the platform's own face. [FontFamily.Default] is that same face on Android, so leaving it alone
 * is the faithful choice, not a placeholder.
 *
 * Two conversions are worth knowing. React Native's numeric `fontWeight` maps onto Compose's
 * [FontWeight] (`"500"` → Medium, `"600"` → SemiBold, `"700"` → Bold, `"800"` → ExtraBold). And
 * React Native's `letterSpacing` is in density-independent points while Compose's is in `sp`, so
 * the two only agree while the user's font scale is 1 — Compose's version is the better behaviour
 * of the two, since tracking should grow with the text it tracks.
 */
object RemnaTextStyles {
    /** `button.tsx` — the capsule label. */
    val ButtonLabel = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.5.sp,
        letterSpacing = 0.1.sp,
    )

    /** `button.tsx` — `TextButton`, a low-emphasis action that reads as a link. */
    val TextButtonLabel = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
    )

    /** `chip.tsx` — the selectable pill's label. */
    val ChipLabel = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
    )

    /** `section-label.tsx` — an uppercase, wide-tracked field label. */
    val SectionLabel = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 11.5.sp,
        letterSpacing = 1.sp,
    )

    /** `form-field.tsx` — typed text inside a field. */
    val FieldValue = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 16.sp,
    )

    /** `form-field.tsx` — the error line, and the amber "confirm this" line. */
    val FieldNote = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 12.5.sp,
    )

    /** `date-time-field.tsx` — the formatted date or time in the tap target. */
    val DateTimeValue = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
    )

    /** `list-row.tsx` — the row's title. */
    val RowTitle = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        letterSpacing = (-0.1).sp,
    )

    /** `list-row.tsx` — the row's second line. */
    val RowSubtitle = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 13.sp,
    )

    /** `detail-row.tsx` — the fact on an icon-led row. */
    val DetailPrimary = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 16.sp,
        lineHeight = 23.sp,
    )

    /** `detail-row.tsx` — the qualifier under it. */
    val DetailSecondary = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 14.sp,
    )

    /** `screen-header.tsx` — the centred title under the two chips. */
    val ScreenTitle = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        letterSpacing = (-0.2).sp,
    )

    /** `type-badge.tsx` — EVENT / WORD. */
    val BadgeLabel = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 11.5.sp,
        letterSpacing = 0.6.sp,
    )

    /** `empty-state.tsx` — the headline. */
    val EmptyTitle = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        letterSpacing = (-0.3).sp,
    )

    /** `empty-state.tsx` — the explanation under it. */
    val EmptyBody = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    )

    /** `home-screen.tsx` — the app's own name at the top of Home. */
    val AppTitle = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        letterSpacing = (-0.4).sp,
    )

    /**
     * `home-screen.tsx` — the hero card's headline. Home does not use it any more since
     * 2026-10-13, see [HomeCardTitle]. The demo header and the Sign in screens still do.
     */
    val HeroTitle = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 31.sp,
        letterSpacing = (-0.4).sp,
    )

    /**
     * The one sentence of Home's screenshot card. Not from the Expo app: the card lost its eyebrow,
     * its list of kinds and its second line on 2026-10-13, and the user picked this smaller title
     * from a drawing.
     */
    val HomeCardTitle = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.3).sp,
        // Two lines of about the same length. Without it a narrow phone puts one word alone on
        // the second line.
        lineBreak = LineBreak.Heading,
    )

    /** `home-screen.tsx` — "Recent". Now the heading of each section of Home. */
    val SectionHeading = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
    )

    /** `home-screen.tsx` — "See all", and the empty-state line beside it. */
    val SectionAction = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
    )

    /** `home-screen.tsx` — the body of Home's inline empty card. */
    val Body = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 15.sp,
    )

    /** `calendar-item-detail-screen.tsx` — the event's own title. */
    val ItemTitle = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 35.sp,
        letterSpacing = (-0.6).sp,
    )

    /** `vocabulary-item-detail-screen.tsx` — the word itself, the largest text in the app. */
    val TermTitle = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 38.sp,
        lineHeight = 42.sp,
        letterSpacing = (-1).sp,
    )

    /** The source sentence a word was taken from, and any other running text in a detail screen. */
    val ItemBody = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    )

    /** The "Saved …" line at the foot of a vocabulary item. */
    val ItemFootnote = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 13.5.sp,
    )

    /**
     * The label of the active nav bar tab, under its icon (`android/PLAN.md` → divergences).
     *
     * Not the Expo value since 2026-10-13. `floating-nav-bar.tsx` has 13.5sp for a label beside
     * the icon. Here the label is under the icon, with the values of Monee's bottom bar: bold,
     * 12sp, a 14sp line. The nav bar computes its height from this line height.
     */
    val NavLabel = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 12.sp,
        lineHeight = 14.sp,
        letterSpacing = (-0.01).em,
    )
}

/**
 * Material's slots, filled from the styles above.
 *
 * Only the three slots Material components actually reach for are overridden — every composable in
 * this design system names its style explicitly, so the rest would be decoration.
 */
val RemnaTypography = Typography(
    headlineMedium = RemnaTextStyles.EmptyTitle,
    bodyMedium = RemnaTextStyles.Body,
    labelLarge = RemnaTextStyles.ButtonLabel,
)
