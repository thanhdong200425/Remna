package com.dong.remna.core.designsystem.components

import androidx.compose.ui.unit.dp
import com.dong.remna.core.designsystem.theme.RemnaColors
import org.junit.Assert.assertEquals
import org.junit.Test

class RemnaFieldToneTest {
    @Test
    fun aFocusedFieldGetsATwoDpPrimaryRingAndKeepsItsFill() {
        val tone = remnaFieldTone(focused = true)

        assertEquals(RemnaColors.Primary, tone.borderColor)
        assertEquals(2.dp, tone.borderWidth)
        assertEquals(RemnaColors.FieldFill, tone.background)
    }

    @Test
    fun aFieldAtRestHasTheThinOutline() {
        val tone = remnaFieldTone()

        assertEquals(RemnaColors.Outline, tone.borderColor)
        assertEquals(1.dp, tone.borderWidth)
    }

    @Test
    fun anErrorBeatsFocus() {
        val tone = remnaFieldTone(error = "Wrong", focused = true)

        assertEquals(RemnaColors.Error, tone.borderColor)
        assertEquals(RemnaColors.ErrorFieldFill, tone.background)
    }

    @Test
    fun needsReviewBeatsFocus() {
        val tone = remnaFieldTone(needsReview = true, focused = true)

        assertEquals(RemnaColors.WarningRing, tone.borderColor)
        assertEquals(RemnaColors.WarningFill, tone.background)
    }
}
