package com.dong.remna.core.data.analytics

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TestLabTest {

    @Test
    fun `only the value true means Test Lab`() {
        assertTrue(isTestLabValue("true"))
        assertFalse(isTestLabValue(null))
        assertFalse(isTestLabValue(""))
        assertFalse(isTestLabValue("false"))
        assertFalse(isTestLabValue("TRUE"))
    }

    @Test
    fun `collection is on only for a build that allows it on a real device`() {
        assertTrue(analyticsCollectionAllowed(buildAllows = true, testLab = false))
        assertFalse(analyticsCollectionAllowed(buildAllows = true, testLab = true))
        assertFalse(analyticsCollectionAllowed(buildAllows = false, testLab = false))
        assertFalse(analyticsCollectionAllowed(buildAllows = false, testLab = true))
    }
}
