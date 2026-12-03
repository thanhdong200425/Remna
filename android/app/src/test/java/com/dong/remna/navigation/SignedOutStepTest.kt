package com.dong.remna.navigation

import com.dong.remna.core.domain.onboarding.OnboardingMilestone
import com.dong.remna.core.domain.onboarding.OnboardingProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What a signed-out user sees: the intro, the acquisition question, the sample demo, then Sign in. */
class SignedOutStepTest {

    @Test
    fun `a new install shows the intro`() {
        assertEquals(SignedOutStep.Intro, signedOutStep(OnboardingProgress(), hasSharedScreenshot = false))
    }

    @Test
    fun `the acquisition question follows the intro`() {
        val seen = OnboardingProgress(setOf(OnboardingMilestone.IntroSeen))

        assertEquals(SignedOutStep.Acquisition, signedOutStep(seen, hasSharedScreenshot = false))
    }

    @Test
    fun `the demo follows the acquisition question`() {
        val asked = OnboardingProgress(setOf(OnboardingMilestone.IntroSeen, OnboardingMilestone.AcquisitionAsked))

        assertEquals(SignedOutStep.Demo, signedOutStep(asked, hasSharedScreenshot = false))
    }

    /** A phone that finished the demo before vc11 has no AcquisitionAsked. It must not see the question. */
    @Test
    fun `a user who finished the demo before vc11 never sees the question`() {
        val before = OnboardingProgress(setOf(OnboardingMilestone.IntroSeen, OnboardingMilestone.SamplePickerDone))

        assertEquals(SignedOutStep.SignIn, signedOutStep(before, hasSharedScreenshot = false))
    }

    @Test
    fun `Sign in follows the demo`() {
        val done = OnboardingProgress(setOf(OnboardingMilestone.IntroSeen, OnboardingMilestone.SamplePickerDone))

        assertEquals(SignedOutStep.SignIn, signedOutStep(done, hasSharedScreenshot = false))
    }

    /** Seeing the result does not end the demo. Only Try it with your screenshot or Skip does. */
    @Test
    fun `the demo stays after its result shows`() {
        val tried = OnboardingProgress(
            setOf(OnboardingMilestone.IntroSeen, OnboardingMilestone.AcquisitionAsked, OnboardingMilestone.SampleTried),
        )

        assertEquals(SignedOutStep.Demo, signedOutStep(tried, hasSharedScreenshot = false))
    }

    /** That user already found the main way into Remnas, and has a screenshot of their own. */
    @Test
    fun `a start from the Share Sheet goes straight to Sign in`() {
        assertEquals(SignedOutStep.SignIn, signedOutStep(OnboardingProgress(), hasSharedScreenshot = true))
    }

    /** Sign in must not show for a moment before the intro. */
    @Test
    fun `nothing is decided before the progress is read`() {
        assertNull(signedOutStep(progress = null, hasSharedScreenshot = false))
    }

    /** A share does not need the progress, so it never waits for the read from disk. */
    @Test
    fun `a start from the Share Sheet does not wait for the progress`() {
        assertEquals(SignedOutStep.SignIn, signedOutStep(progress = null, hasSharedScreenshot = true))
    }
}
