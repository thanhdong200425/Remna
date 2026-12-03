package com.dong.remna.core.domain.onboarding

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.feedback.FeedbackCategory
import com.dong.remna.core.testing.FakeAcquisitionNoteStore
import com.dong.remna.core.testing.FakeFeedbackRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SendPendingAcquisitionNoteTest {

    private val feedback = FakeFeedbackRepository()

    @Test
    fun `no text waiting sends nothing`() = runTest {
        SendPendingAcquisitionNote(FakeAcquisitionNoteStore(), feedback)()

        assertTrue(feedback.sent.isEmpty())
    }

    @Test
    fun `a waiting text is sent as Other feedback with the prefix, then cleared`() = runTest {
        val store = FakeAcquisitionNoteStore("a newsletter")

        SendPendingAcquisitionNote(store, feedback)()

        assertEquals(listOf("[acquisition] a newsletter"), feedback.sent)
        assertEquals(listOf(FeedbackCategory.Other), feedback.sentCategories)
        assertNull(store.pendingNote.first())
    }

    /** No network or the 5-per-day limit: keep the text for the next start. */
    @Test
    fun `a failed send keeps the text`() = runTest {
        val store = FakeAcquisitionNoteStore("a newsletter")
        feedback.sendResult = AppResult.Failure(DomainError.Network)

        SendPendingAcquisitionNote(store, feedback)()

        assertEquals("a newsletter", store.pendingNote.first())
        assertEquals(0, store.clears)
    }

    /** Idempotent: a second call after a success sends nothing. */
    @Test
    fun `calling twice sends once`() = runTest {
        val store = FakeAcquisitionNoteStore("a newsletter")
        val send = SendPendingAcquisitionNote(store, feedback)

        send()
        send()

        assertEquals(1, feedback.sent.size)
    }

    @Test
    fun `the stored text is trimmed and cut, and blank text is dropped`() {
        assertEquals("a blog", cleanAcquisitionNote("  a blog \n"))
        assertNull(cleanAcquisitionNote("   "))
        assertEquals(MAX_ACQUISITION_NOTE_CHARS, cleanAcquisitionNote("y".repeat(500))!!.length)
    }
}
