package com.dong.remna.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** `spacing` from `expo/src/constants/theme.ts`. */
object RemnaSpacing {
    val Small = 8.dp
    val Medium = 16.dp
    val Large = 24.dp
    val XLarge = 32.dp
}

/**
 * `radii` from `expo/src/constants/theme.ts`.
 *
 * The React Native styles pair every one of these with `borderCurve: "continuous"`, an iOS-only
 * squircle that Android ignores, so [RoundedCornerShape] is the exact Android behaviour, not an
 * approximation of it.
 */
object RemnaRadii {
    val Field = 14.dp
    val Card = 22.dp
    val Hero = 28.dp

    /** `999` in the stylesheet: a full capsule, whatever the height. */
    val Pill = RoundedCornerShape(percent = 50)

    val FieldShape = RoundedCornerShape(Field)
    val CardShape = RoundedCornerShape(Card)
    val HeroShape = RoundedCornerShape(Hero)
}

/** `controlHeight` from `expo/src/constants/theme.ts`. Every button is a full-round capsule. */
object RemnaControlHeight {
    val Primary = 52.dp
    val Secondary = 46.dp
    val Chip = 44.dp
    val ChipSmall = 38.dp
}
