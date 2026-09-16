package com.dong.remna.core.common

import kotlinx.datetime.UtcOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The timezone sheet's matcher. No Expo counterpart — the shipping app has a text box, not a picker.
 *
 * Rows are built by hand here rather than read from [timeZoneOptions], so the suite does not change
 * its answer in March and November when half the world's offsets move.
 */
class TimeZoneSearchTest {

    @Test
    fun `labels a whole-hour offset without minutes`() {
        assertEquals("GMT+7", offsetLabelOf(UtcOffset(hours = 7)))
        assertEquals("GMT-5", offsetLabelOf(UtcOffset(hours = -5)))
    }

    @Test
    fun `labels a half-hour offset with its minutes`() {
        assertEquals("GMT+5:30", offsetLabelOf(UtcOffset(hours = 5, minutes = 30)))
        assertEquals("GMT-3:30", offsetLabelOf(UtcOffset(hours = -3, minutes = -30)))
    }

    @Test
    fun `labels UTC plainly`() {
        assertEquals("GMT", offsetLabelOf(UtcOffset(hours = 0)))
    }

    /** `Asia/Ho_Chi_Minh` is three words to a reader, so it has to be three words to the matcher. */
    @Test
    fun `finds a zone by words in its name`() {
        assertTrue(matches("ho chi"))
        assertTrue(matches("asia"))
        assertTrue(matches("minh"))
    }

    @Test
    fun `ignores case`() {
        assertTrue(matches("HO CHI"))
        assertTrue(matches("Asia/Ho_Chi_Minh"))
    }

    @Test
    fun `finds a zone by its offset, however the user writes it`() {
        assertTrue(matches("gmt+7"))
        assertTrue(matches("+7"))
        assertTrue(matches("+07:00"))
        assertTrue(matches("7"))
    }

    @Test
    fun `does not match an unrelated query`() {
        assertFalse(matches("berlin"))
        assertFalse(matches("+9"))
    }

    @Test
    fun `a blank query keeps every row`() {
        val options = listOf(saigon(), newYork())

        assertEquals(options, searchTimeZones(options, ""))
        assertEquals(options, searchTimeZones(options, "   "))
    }

    @Test
    fun `filters the list down to the matching rows`() {
        val options = listOf(saigon(), newYork())

        assertEquals(listOf(newYork()), searchTimeZones(options, "york"))
        assertEquals(listOf(saigon()), searchTimeZones(options, "gmt+7"))
    }

    @Test
    fun `reads an underscored id back as spaced words`() {
        assertEquals("Asia / Ho Chi Minh", saigon().displayName)
    }

    private fun matches(query: String): Boolean = searchTimeZones(listOf(saigon()), query).isNotEmpty()

    private fun saigon() = timeZoneOptionOf("Asia/Ho_Chi_Minh", UtcOffset(hours = 7))

    private fun newYork() = timeZoneOptionOf("America/New_York", UtcOffset(hours = -5))
}
