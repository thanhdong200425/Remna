package com.dong.remna.feature.draft.ui.place

import app.cash.turbine.test
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.common.FieldMessage
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.analysis.DraftAnalysis
import com.dong.remna.core.domain.analysis.PersistedFlow
import com.dong.remna.core.domain.analysis.SampleKind
import com.dong.remna.core.domain.calendar.CalendarDraft
import com.dong.remna.core.domain.place.PlaceCard
import com.dong.remna.core.domain.place.PlaceDraft
import com.dong.remna.core.domain.place.PlaceField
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

class ReviewPlaceViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    // --- what arrives on screen ------------------------------------------------------------------

    @Test
    fun `the first candidate reaches the screen`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(lumen, state.card)
        assertEquals(emptyMap<PlaceField, FieldMessage>(), state.errors)
        assertTrue(state.canChooseAnother)
        assertFalse(state.isSample)
    }

    @Test
    fun `a draft with one place offers no other place`() = runTest {
        val viewModel = viewModel(flowWith(PlaceDraft(candidates = listOf(lumen))))
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.canChooseAnother)
    }

    /** Resume after the app was closed: the stored draft has the chosen place and the edits. */
    @Test
    fun `a stored choice and its edits reach the screen`() = runTest {
        val stored = draft.select(1).withCard(giang.copy(note = "Egg coffee since 1946"))

        val viewModel = viewModel(flowWith(stored))
        advanceUntilIdle()

        assertEquals(giang.copy(note = "Egg coffee since 1946"), viewModel.uiState.value.card)
    }

    @Test
    fun `a flow with no place draft leaves`() = runTest {
        val viewModel = viewModel(PersistedFlow())

        viewModel.events.test {
            advanceUntilIdle()
            assertEquals(ReviewPlaceEvent.Left, awaitItem())
        }
    }

    // --- editing --------------------------------------------------------------------------------

    @Test
    fun `every edit is stored, in the selected candidate`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onCardChange(lumen.copy(note = "Go early"))
        advanceUntilIdle()

        assertEquals("Go early", viewModel.uiState.value.card?.note)
        assertEquals(draft.withCard(lumen.copy(note = "Go early")), repository.persistedPlaceDrafts.single())
        assertTrue(repository.flow.value.draftEdited)
    }

    /** The collector also runs on the write of this screen. It must not put old text back. */
    @Test
    fun `the text on the screen is not replaced by the stored copy`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.onCardChange(lumen.copy(name = "Cafe Lume"))
        viewModel.onCardChange(lumen.copy(name = "Cafe Lumen 2"))
        advanceUntilIdle()

        assertEquals("Cafe Lumen 2", viewModel.uiState.value.card?.name)
    }

    @Test
    fun `an edit that leaves no name and no address shows the field error`() = runTest {
        val viewModel = viewModel(flowWith(PlaceDraft(candidates = listOf(PlaceCard(name = "Cafe Lumen")))))
        advanceUntilIdle()

        viewModel.onCardChange(PlaceCard(name = null))

        assertEquals(
            mapOf(PlaceField.Name to FieldMessage.Key.NameOrAddressRequired),
            viewModel.uiState.value.errors,
        )
    }

    // --- another candidate ----------------------------------------------------------------------

    @Test
    fun `choosing another candidate shows its fields and keeps the edits of the first`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()
        viewModel.onCardChange(lumen.copy(note = "Go early"))

        viewModel.onChooseClick()
        assertTrue(viewModel.uiState.value.showChoices)
        viewModel.onCandidatePicked(1)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.showChoices)
        assertEquals(giang, viewModel.uiState.value.card)
        assertEquals(1, repository.persistedPlaceDrafts.last().selected)

        viewModel.onCandidatePicked(0)
        assertEquals("Go early", viewModel.uiState.value.card?.note)
    }

    /** Only a look at another place. A kind switch after it must not ask about lost changes. */
    @Test
    fun `choosing another candidate is not an edit`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onCandidatePicked(1)
        advanceUntilIdle()

        assertFalse(repository.flow.value.draftEdited)
    }

    @Test
    fun `closing the list changes nothing`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onChooseClick()
        viewModel.onChoiceDismiss()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.showChoices)
        assertEquals(lumen, viewModel.uiState.value.card)
        assertTrue(repository.persistedPlaceDrafts.isEmpty())
    }

    // --- saving ---------------------------------------------------------------------------------

    /** The button is never disabled. The notice and the field error say what is wrong. */
    @Test
    fun `an invalid save shows the notice and sends nothing`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith(PlaceDraft(candidates = listOf(PlaceCard(note = "Tea")))))
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onSave()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.showInvalidNotice)
        assertTrue(repository.confirmedPlaces.isEmpty())

        // The next edit takes the notice away.
        viewModel.onCardChange(PlaceCard(name = "Paper Lantern", note = "Tea"))
        assertFalse(viewModel.uiState.value.showInvalidNotice)
    }

    @Test
    fun `a save sends the place on the screen and opens its item`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()
        viewModel.onCandidatePicked(1)
        viewModel.onCardChange(giang.copy(address = "39 Nguyen Huu Huan"))

        viewModel.events.test {
            viewModel.onSave()
            advanceUntilIdle()
            assertEquals(ReviewPlaceEvent.Saved("place-1"), awaitItem())
        }
        assertEquals(listOf(giang.copy(address = "39 Nguyen Huu Huan")), repository.confirmedPlaces)
    }

    @Test
    fun `a failed save keeps the fields and shows the reason`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        repository.confirmPlaceResult = AppResult.Failure(DomainError.Network)
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onSave()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(DomainError.Network, state.error)
        assertFalse(state.saving)
        assertEquals(lumen, state.card)
    }

    @Test
    fun `a second tap while saving sends one request`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onSave()
        viewModel.onSave()
        advanceUntilIdle()

        assertEquals(1, repository.confirmedPlaces.size)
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

            assertEquals(ReviewPlaceEvent.Saved("place-1"), awaitItem())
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
            repository.flow.value = PersistedFlow(
                analysis = DraftAnalysis.Calendar(
                    analysisId = "an_1",
                    expiresAt = EXPIRES_AT,
                    draft = CalendarDraft(title = "Team dinner", timeZone = "UTC"),
                ),
            )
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
            repository.flow.value = PersistedFlow(
                analysis = DraftAnalysis.Calendar(
                    analysisId = "an_1",
                    expiresAt = EXPIRES_AT,
                    draft = CalendarDraft(title = "Team dinner", timeZone = "UTC"),
                ),
            )
            advanceUntilIdle()

            assertEquals(ReviewPlaceEvent.Left, awaitItem())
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
            assertEquals(ReviewPlaceEvent.Left, awaitItem())
            assertEquals(1, repository.rejectCalls)
        }
    }

    // --- onboarding sample ----------------------------------------------------------------------
    // No sample is a place. These are the paths of a sample that the AI reads as a place.

    @Test
    fun `saving a sample ends the sample instead of opening the place`() = runTest {
        val viewModel = viewModel(flowWith().copy(sample = SampleKind.Event))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isSample)

        viewModel.events.test {
            viewModel.onSave()
            advanceUntilIdle()
            assertEquals(ReviewPlaceEvent.SampleFinished(saved = true), awaitItem())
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
            assertEquals(ReviewPlaceEvent.SampleFinished(saved = false), awaitItem())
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
            assertEquals(ReviewPlaceEvent.Left, awaitItem())
        }
        assertEquals(1, repository.rejectCalls)
    }

    // --- helpers --------------------------------------------------------------------------------

    private fun viewModel(
        flow: PersistedFlow = flowWith(),
        repository: FakeAnalysisFlowRepository = FakeAnalysisFlowRepository(flow),
    ) = ReviewPlaceViewModel(repository)

    private fun flowWith(value: PlaceDraft = draft) = PersistedFlow(
        analysis = DraftAnalysis.Place(
            analysisId = "an_1",
            expiresAt = EXPIRES_AT,
            alternativeKinds = listOf(AnalysisKind.Calendar),
            draft = value,
        ),
    )

    private companion object {
        const val EXPIRES_AT = "2026-09-10T00:00:00.000Z"

        val lumen = PlaceCard(name = "Cafe Lumen", address = "12 Hang Bac, Hanoi", note = "Egg coffee")
        val giang = PlaceCard(name = "Giang Cafe")
        val draft = PlaceDraft(candidates = listOf(lumen, giang))
    }
}
