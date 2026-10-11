package com.dong.remna.navigation

import com.dong.remna.core.domain.onboarding.OnboardingMilestone
import com.dong.remna.core.domain.onboarding.OnboardingProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** When a signed-out user sees the intro before Sign in. */
class SessionGateIntroTest {

    @Test
    fun `a new install shows the intro`() {
        assertEquals(true, showsIntro(OnboardingProgress(), hasSharedScreenshot = false))
    }

    @Test
    fun `the intro shows once`() {
        val seen = OnboardingProgress(setOf(OnboardingMilestone.IntroSeen))

        assertEquals(false, showsIntro(seen, hasSharedScreenshot = false))
    }

    /** That user already found the main way into Remnas. Sign in still comes first. */
    @Test
    fun `a start from the Share Sheet skips the intro`() {
        assertEquals(false, showsIntro(OnboardingProgress(), hasSharedScreenshot = true))
    }

    /** Sign in must not show for a moment before the intro. */
    @Test
    fun `nothing is decided before the progress is read`() {
        assertNull(showsIntro(progress = null, hasSharedScreenshot = false))
    }

    /** A share does not need the progress, so it never waits for the read from disk. */
    @Test
    fun `a start from the Share Sheet does not wait for the progress`() {
        assertEquals(false, showsIntro(progress = null, hasSharedScreenshot = true))
    }
}
