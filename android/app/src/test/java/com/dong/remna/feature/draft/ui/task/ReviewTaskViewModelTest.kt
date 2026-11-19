package com.dong.remna.feature.draft.ui.task

import app.cash.turbine.test
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.common.FieldMessage
import com.dong.remna.core.domain.analysis.DraftAnalysis
import com.dong.remna.core.domain.analysis.PersistedFlow
import com.dong.remna.core.domain.task.TaskCard
import com.dong.remna.core.domain.task.TaskDraft
import com.dong.remna.core.domain.task.TaskField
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ReviewTaskViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the first task reaches the screen`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(report, viewModel.uiState.value.card)
        assertTrue(viewModel.uiState.value.canChooseAnother)
        assertEquals(emptyMap<TaskField, FieldMessage>(), viewModel.uiState.value.errors)
    }

    @Test
    fun `a flow with no task draft leaves`() = runTest {
        val viewModel = viewModel(PersistedFlow())

        viewModel.events.test {
            advanceUntilIdle()
            assertEquals(ReviewTaskEvent.Left, awaitItem())
        }
    }

    @Test
    fun `every edit is stored, and the draft counts as edited`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onCardChange(report.copy(dueTime = "17:00"))
        advanceUntilIdle()

        assertEquals("17:00", repository.persistedTaskDrafts.single().card.dueTime)
        assertTrue(repository.flow.value.draftEdited)
    }

    /** Another task of the draft is a look at another task, not an edit. */
    @Test
    fun `choosing another task is not an edit`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onCandidatePicked(1)
        advanceUntilIdle()

        assertEquals(milk, viewModel.uiState.value.card)
        assertFalse(repository.flow.value.draftEdited)
    }

    @Test
    fun `save with errors shows the notice and sends nothing`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onCardChange(report.copy(title = null))
        viewModel.onSave()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.showInvalidNotice)
        assertEquals(emptyList<TaskCard>(), repository.confirmedTasks)
    }

    @Test
    fun `save sends the card on screen and opens the saved task`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.onSave()
            advanceUntilIdle()
            assertEquals(ReviewTaskEvent.Saved("task-1"), awaitItem())
        }
        assertEquals(listOf(report), repository.confirmedTasks)
    }

    @Test
    fun `a failed save keeps the screen with the reason`() = runTest {
        val repository = FakeAnalysisFlowRepository(flowWith())
        repository.confirmTaskResult = AppResult.Failure(DomainError.Network)
        val viewModel = viewModel(repository = repository)
        advanceUntilIdle()

        viewModel.onSave()
        advanceUntilIdle()

        assertEquals(DomainError.Network, viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.saving)
    }

    private fun viewModel(
        flow: PersistedFlow = flowWith(),
        repository: FakeAnalysisFlowRepository = FakeAnalysisFlowRepository(flow),
    ) = ReviewTaskViewModel(repository)

    private fun flowWith(value: TaskDraft = draft) = PersistedFlow(
        analysis = DraftAnalysis.Task(analysisId = "an_1", expiresAt = "2026-09-10T00:00:00.000Z", draft = value),
    )

    private companion object {
        val report = TaskCard(title = "Send the report", dueDate = "2026-10-16")
        val milk = TaskCard(title = "Buy milk")
        val draft = TaskDraft(candidates = listOf(report, milk), timeZone = "Asia/Ho_Chi_Minh")
    }
}
