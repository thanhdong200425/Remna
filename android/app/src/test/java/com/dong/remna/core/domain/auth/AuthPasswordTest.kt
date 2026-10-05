package com.dong.remna.core.domain.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthPasswordTest {
    @Test
    fun theMinimumLengthMatchesTheBackend() {
        assertEquals(8, MIN_PASSWORD_LENGTH)
    }

    @Test
    fun sevenCharactersIsTooShort() {
        assertFalse(hasMinimumPasswordLength("1234567"))
    }

    @Test
    fun eightCharactersIsLongEnough() {
        assertTrue(hasMinimumPasswordLength("12345678"))
    }

    @Test
    fun anEmptyPasswordIsTooShort() {
        assertFalse(hasMinimumPasswordLength(""))
    }

    @Test
    fun anEmojiCountsAsOneCharacter() {
        // Seven emoji are 14 UTF-16 units but only seven code points.
        assertFalse(hasMinimumPasswordLength("😀".repeat(7)))
        assertTrue(hasMinimumPasswordLength("😀".repeat(8)))
    }

    @Test
    fun aCompatibilityCharacterIsCountedAfterNormalization() {
        // NFKC turns the ligature "ﬁ" into "fi", so four of them become eight characters.
        assertTrue(hasMinimumPasswordLength("ﬁ".repeat(4)))
        assertFalse(hasMinimumPasswordLength("ﬁ".repeat(3)))
    }
}
