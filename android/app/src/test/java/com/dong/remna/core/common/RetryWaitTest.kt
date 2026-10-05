package com.dong.remna.core.common

import org.junit.Assert.assertEquals
import org.junit.Test

class RetryWaitTest {
    @Test
    fun `a missing header is the approved one minute`() {
        assertEquals(RetryWait.Minutes(1), retryWait(null))
        assertEquals(RetryWait.Minutes(1), retryWait(0))
    }

    @Test
    fun `under a minute stays in seconds and sixty is one minute`() {
        assertEquals(RetryWait.Seconds(45), retryWait(45))
        assertEquals(RetryWait.Minutes(1), retryWait(60))
        assertEquals(RetryWait.Minutes(2), retryWait(61))
    }
}
