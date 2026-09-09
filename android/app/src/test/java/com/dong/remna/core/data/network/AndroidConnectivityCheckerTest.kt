package com.dong.remna.core.data.network

import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidConnectivityCheckerTest {
    @Test
    fun `a missing ConnectivityManager is treated as online, not offline`() {
        assertTrue(AndroidConnectivityChecker(null).hasValidatedInternet())
    }
}
