package com.dong.remna.feature.draft.ui

import app.cash.turbine.test
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.calendar.PruneResult
import com.dong.remna.core.testing.FakeAnalysisFlowRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/**
 * What the app-start prune tells the user. The prune itself is covered by
 * `DefaultAnalysisFlowRepositoryTest`; this checks only which results become a message.
 */
class FlowMaintenanceViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the prune runs once when the view model is created`() = runTest {
        val repository = FakeAnalysisFlowRepository()

        FlowMaintenanceViewModel(repository)
        advanceUntilIdle()

        assertEquals(1, repository.pruneCalls)
    }

    @Test
    fun `a deleted orphaned event is reported`() = runTest {
        val viewModel = viewModelWith(AppResult.Success(PruneResult.DeletedOrphanedEvent))

        viewModel.messages.test {
            assertEquals(FlowMaintenanceMessage.OrphanedEventRemoved, awaitItem())
        }
    }

    /** The user is the only one who can remove that event now, so they have to hear about it. */
    @Test
    fun `an orphaned event that could not be deleted is reported`() = runTest {
        val viewModel = viewModelWith(AppResult.Success(PruneResult.OrphanedEventLeft))

        viewModel.messages.test {
            assertEquals(FlowMaintenanceMessage.OrphanedEventLeft, awaitItem())
        }
    }

    /** The last thing the user saw was "Retry saving", so the finished save is reported once. */
    @Test
    fun `a pending event the server had already saved is reported`() = runTest {
        val viewModel = viewModelWith(AppResult.Success(PruneResult.FinishedSaving))

        viewModel.messages.test {
            assertEquals(FlowMaintenanceMessage.PendingEventSaved, awaitItem())
        }
    }

    /** Nothing of the user's existed, so nothing is said. */
    @Test
    fun `a dropped draft says nothing`() = runTest {
        val viewModel = viewModelWith(AppResult.Success(PruneResult.DroppedDraft))
        advanceUntilIdle()

        viewModel.messages.test { expectNoEvents() }
    }

    /** Offline at start: the flow is kept and the next start tries again, so there is nothing to report. */
    @Test
    fun `a failed prune says nothing`() = runTest {
        val viewModel = viewModelWith(AppResult.Failure(DomainError.Network))
        advanceUntilIdle()

        viewModel.messages.test { expectNoEvents() }
    }

    private fun viewModelWith(result: AppResult<PruneResult>): FlowMaintenanceViewModel =
        FlowMaintenanceViewModel(FakeAnalysisFlowRepository().apply { pruneResult = result })
}
