package com.dong.remna.feature.draft.ui.note

import app.cash.turbine.test
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.common.FieldMessage
import com.dong.remna.core.domain.analysis.DraftAnalysis
import com.dong.remna.core.domain.analysis.PersistedFlow
import com.dong.remna.core.domain.analysis.SampleKind
import com.dong.remna.core.domain.calendar.CalendarDraft
import com.dong.remna.core.domain.note.NoteDraft
import com.dong.remna.core.domain.note.NoteField
import com.dong.remna.core.testing.FakeAnalysisFlowRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ReviewNoteViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    // --- what arrives on screen ------------------------------------------------------------------

    @Test
    fun `the note of the draft reaches the screen`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(oats, state.draft)
        assertEquals(emptyMap<NoteField, FieldMessage>(), state.errors)
        assertFalse(state.isSample)
    }

    @Test
    fun `a flow with no note draft leaves`() = runTest {
        val viewModel = viewModel(PersistedFlow())

        viewModel.events.test {
            advanceUntilIdle()
            assertEquals(ReviewNoteEvent.Left, awaitItem())
        }
    }

    // --- editing --------------------------------------------------------------------------------

    @Test
    fun `every edit is stored`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onDraftChange(oats.copy(title = "Breakfast"))
        advanceUntilIdle()

        assertEquals("Breakfast", viewModel.uiState.value.draft?.title)
        assertEquals(oats.copy(title = "Breakfast"), repository.persistedNoteDrafts.single())
        assertTrue(repository.flow.value.draftEdited)
    }

    /** The collector also runs on the write of this screen. It must not put old text back. */
    @Test
    fun `the text on the screen is not replaced by the stored copy`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.onDraftChange(oats.copy(text = "½ cup oat"))
        viewModel.onDraftChange(oats.copy(text = "½ cup oats, soaked"))
        advanceUntilIdle()

        assertEquals("½ cup oats, soaked", viewModel.uiState.value.draft?.text)
    }

    @Test
    fun `an edit that leaves no text and no link shows the field error`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.onDraftChange(oats.copy(text = null, links = listOf("")))

        assertEquals(mapOf(NoteField.Text to FieldMessage.Key.TextOrLinkRequired), viewModel.uiState.value.errors)
    }

    @Test
    fun `a link row that is not a web link shows the error on that row`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.onDraftChange(oats.copy(links = listOf("https://example.com/overnight-oats", "javascript:alert(1)")))

        assertEquals(mapOf(NoteField.Link(1) to FieldMessage.Key.NotALink), viewModel.uiState.value.errors)
    }

    // --- saving ---------------------------------------------------------------------------------

    /** The button is never disabled. The notice and the field error say what is wrong. */
    @Test
    fun `an invalid save shows the notice and sends nothing`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith(NoteDraft(title = "Oats")))
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onSave()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.showInvalidNotice)
        assertTrue(repository.confirmedNotes.isEmpty())

        // The next edit takes the notice away.
        viewModel.onDraftChange(NoteDraft(title = "Oats", text = "½ cup oats"))
        assertFalse(viewModel.uiState.value.showInvalidNotice)
    }

    /** An emptied link row goes to the server as it is. The server drops it. */
    @Test
    fun `a save sends the note on the screen and opens its item`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()
        val edited = oats.copy(title = null, links = listOf(""))
        viewModel.onDraftChange(edited)

        viewModel.events.test {
            viewModel.onSave()
            advanceUntilIdle()
            assertEquals(ReviewNoteEvent.Saved("note-1"), awaitItem())
        }
        assertEquals(listOf(edited), repository.confirmedNotes)
    }

    @Test
    fun `a failed save keeps the fields and shows the reason`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        repository.confirmNoteResult = AppResult.Failure(DomainError.Network)
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onSave()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(DomainError.Network, state.error)
        assertFalse(state.saving)
        assertEquals(oats, state.draft)
    }

    @Test
    fun `a second tap while saving sends one request`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onSave()
        viewModel.onSave()
        advanceUntilIdle()

        assertEquals(1, repository.confirmedNotes.size)
    }

    /** A save empties the flow before this screen is finished. That is not "nothing to show". */
    @Test
    fun `an empty flow during a save does not send the user Home`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onSave()
            repository.flow.value = PersistedFlow()
            advanceUntilIdle()

            assertEquals(ReviewNoteEvent.Saved("note-1"), awaitItem())
            expectNoEvents()
        }
    }

    // --- kind switch ----------------------------------------------------------------------------

    /**
     * The switch screen opens in place of this one, and the flow then holds a draft of another
     * kind. Without the flag, this screen would also send the user Home.
     */
    @Test
    fun `nothing navigates from here after a kind switch started`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onSwitchKindStarted()
            repository.flow.value = PersistedFlow(analysis = calendarAnalysis)
            advanceUntilIdle()

            expectNoEvents()
        }
    }

    @Test
    fun `a draft of another kind with no switch started leaves`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.events.test {
            repository.flow.value = PersistedFlow(analysis = calendarAnalysis)
            advanceUntilIdle()

            assertEquals(ReviewNoteEvent.Left, awaitItem())
        }
    }

    // --- discarding -----------------------------------------------------------------------------

    @Test
    fun `discard asks first, then clears the flow and leaves`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onDiscardRequest()
        assertTrue(viewModel.uiState.value.showDiscardDialog)
        assertEquals(0, repository.rejectCalls)

        viewModel.onDiscardDismiss()
        assertFalse(viewModel.uiState.value.showDiscardDialog)

        viewModel.events.test {
            viewModel.onDiscardRequest()
            viewModel.onDiscardConfirm()
            advanceUntilIdle()
            assertEquals(ReviewNoteEvent.Left, awaitItem())
            assertEquals(1, repository.rejectCalls)
        }
    }

    // --- onboarding sample ----------------------------------------------------------------------
    // No sample is a note. These are the paths of a sample that the AI reads as a note.

    @Test
    fun `saving a sample ends the sample instead of opening the note`() = runTest {
        val viewModel = viewModel(flowWith().copy(sample = SampleKind.Event))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isSample)

        viewModel.events.test {
            viewModel.onSave()
            advanceUntilIdle()
            assertEquals(ReviewNoteEvent.SampleFinished(saved = true), awaitItem())
        }
    }

    @Test
    fun `a sample is discarded without the dialog`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith().copy(sample = SampleKind.Event))
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onDiscardRequest()
            advanceUntilIdle()
            assertEquals(ReviewNoteEvent.SampleFinished(saved = false), awaitItem())
        }
        assertNull(viewModel.uiState.value.error)
        assertEquals(1, repository.rejectCalls)
    }

    @Test
    fun `skipping the demo discards the sample and leaves, without the share guide`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith().copy(sample = SampleKind.Event))
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onSkipDemo()
            advanceUntilIdle()
            assertEquals(ReviewNoteEvent.Left, awaitItem())
        }
        assertEquals(1, repository.rejectCalls)
    }

    // --- helpers --------------------------------------------------------------------------------

    private fun viewModel(
        flow: PersistedFlow = flowWith(),
        repository: FakeAnalysisFlowRepository = FakeAnalysisFlowRepository(flow),
    ) = ReviewNoteViewModel(repository)

    private fun flowWith(value: NoteDraft = oats) = PersistedFlow(
        analysis = DraftAnalysis.Note(analysisId = "an_1", expiresAt = EXPIRES_AT, draft = value),
    )

    private companion object {
        const val EXPIRES_AT = "2026-09-10T00:00:00.000Z"

        // Invented values. The domain is example.com.
        val oats = NoteDraft(
            title = "Overnight oats",
            text = "½ cup oats\n½ cup milk",
            links = listOf("https://example.com/overnight-oats"),
        )

        val calendarAnalysis = DraftAnalysis.Calendar(
            analysisId = "an_1",
            expiresAt = EXPIRES_AT,
            draft = CalendarDraft(title = "Team dinner", timeZone = "UTC"),
        )
    }
}
