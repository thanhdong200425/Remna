package com.dong.remna.core.designsystem.components

import org.junit.Assert.assertEquals
import org.junit.Test

/** The fill of the scan bar is the part that is left, like the text "2 of 3 scans left this week". */
class RemnaUsageBarTest {
    @Test
    fun aFullWeekFillsTheWholeBar() {
        assertEquals(1f, leftFraction(left = 3, limit = 3))
    }

    @Test
    fun theFillShrinksAsScansAreUsed() {
        assertEquals(1f / 3, leftFraction(left = 1, limit = 3))
        assertEquals(0.6f, leftFraction(left = 18, limit = 30))
    }

    @Test
    fun nothingLeftIsAnEmptyBar() {
        assertEquals(0f, leftFraction(left = 0, limit = 3))
    }

    @Test
    fun aLimitOfZeroIsAnEmptyBar() {
        assertEquals(0f, leftFraction(left = 0, limit = 0))
        assertEquals(0f, leftFraction(left = 2, limit = -1))
    }

    @Test
    fun moreLeftThanTheLimitStaysAFullBar() {
        assertEquals(1f, leftFraction(left = 5, limit = 3))
    }
}
