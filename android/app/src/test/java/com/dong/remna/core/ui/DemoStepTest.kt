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

    /** No sample is a place. This is the demo of a sample that the AI reads as a place. */
    @Test
    fun `a demo that ends with a place has three steps`() {
        assertEquals(DemoStep(2, 3), DemoStep.ReviewPlace)
        assertEquals(DemoStep(3, 3), DemoStep.shareGuide(DemoStep.totalFor(AnalysisKind.Place)))
    }

    /** No sample is a note. This is the demo of a sample that the AI reads as a note. */
    @Test
    fun `a demo that ends with a note has three steps`() {
        assertEquals(DemoStep(2, 3), DemoStep.ReviewItem)
        assertEquals(DemoStep(3, 3), DemoStep.shareGuide(DemoStep.totalFor(AnalysisKind.Note)))
    }

    @Test
    fun `a demo that ends with a contact has three steps`() {
        assertEquals(DemoStep(2, 3), DemoStep.ReviewContact)
        assertEquals(DemoStep(3, 3), DemoStep.shareGuide(DemoStep.totalFor(AnalysisKind.Contact)))
    }
}
