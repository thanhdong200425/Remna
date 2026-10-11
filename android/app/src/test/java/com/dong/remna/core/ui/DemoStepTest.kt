package com.dong.remna.core.ui

import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.analysis.SampleKind
import org.junit.Assert.assertEquals
import org.junit.Test

/** The step numbers of the demo header. The user chose them on 2026-10-11. */
class DemoStepTest {

    @Test
    fun `the event demo has three steps`() {
        assertEquals(DemoStep(1, 3), DemoStep.preview(SampleKind.Event))
        assertEquals(DemoStep(2, 3), DemoStep.EventDraft)
        assertEquals(DemoStep(3, 3), DemoStep.shareGuide(DemoStep.totalFor(AnalysisKind.Calendar)))
    }

    /** Choose word and Review word are two steps, so the word demo has one step more. */
    @Test
    fun `the word demo has four steps`() {
        assertEquals(DemoStep(1, 4), DemoStep.preview(SampleKind.Word))
        assertEquals(DemoStep(2, 4), DemoStep.ChooseWord)
        assertEquals(DemoStep(3, 4), DemoStep.ReviewWord)
        assertEquals(DemoStep(4, 4), DemoStep.shareGuide(DemoStep.totalFor(AnalysisKind.Vocabulary)))
    }
}
