package com.dong.remna.feature.splash

import android.content.Intent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SplashStartTest {
    @Test
    fun aColdStartFromTheLauncherPlaysTheSplash() {
        assertTrue(showsSplashOnStart(isColdStart = true, action = Intent.ACTION_MAIN))
    }

    @Test
    fun aColdStartWithNoActionPlaysTheSplash() {
        assertTrue(showsSplashOnStart(isColdStart = true, action = null))
    }

    @Test
    fun aColdStartFromTheShareSheetSkipsTheSplash() {
        assertFalse(showsSplashOnStart(isColdStart = true, action = Intent.ACTION_SEND))
    }

    @Test
    fun aRecreationNeverPlaysTheSplashAgain() {
        assertFalse(showsSplashOnStart(isColdStart = false, action = Intent.ACTION_MAIN))
    }
}
