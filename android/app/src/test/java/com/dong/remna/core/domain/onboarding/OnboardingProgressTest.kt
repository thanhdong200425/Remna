package com.dong.remna.core.domain.onboarding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingProgressTest {

    @Test
    fun `a new install shows the checklist with no step done`() {
        val progress = OnboardingProgress()

        assertTrue(progress.showChecklist)
        assertEquals(emptySet<ChecklistStep>(), progress.doneSteps)
        assertFalse(progress.introSeen)
        assertFalse(progress.samplePickerDone)
    }

    /** The intro, the sample picker and the share guide are not checklist rows, so they are not steps. */
    @Test
    fun `only the three checklist milestones count as steps`() {
        val progress = OnboardingProgress(
            setOf(
                OnboardingMilestone.IntroSeen,
                OnboardingMilestone.SamplePickerDone,
                OnboardingMilestone.ShareGuideSeen,
                OnboardingMilestone.SampleTried,
            ),
        )

        assertEquals(setOf(ChecklistStep.TrySample), progress.doneSteps)
        assertTrue(progress.showChecklist)
    }

    @Test
    fun `the checklist hides once every step is done`() {
        val progress = OnboardingProgress(ChecklistStep.entries.map { it.milestone }.toSet())

        assertFalse(progress.showChecklist)
    }

    @Test
    fun `the checklist hides when the user hides it, whatever is done`() {
        val progress = OnboardingProgress(setOf(OnboardingMilestone.ChecklistHidden))

        assertFalse(progress.showChecklist)
    }

    @Test
    fun `the intro and the sample picker are separate flags`() {
        val progress = OnboardingProgress(setOf(OnboardingMilestone.IntroSeen))

        assertTrue(progress.introSeen)
        assertFalse(progress.samplePickerDone)
    }
}
