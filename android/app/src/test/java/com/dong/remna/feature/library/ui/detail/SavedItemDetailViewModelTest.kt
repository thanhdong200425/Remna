package com.dong.remna.feature.library.ui.detail

import app.cash.turbine.test
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.testing.FakeSavedItemsRepository
import com.dong.remna.core.testing.SavedItemFixtures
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

class SavedItemDetailViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeSavedItemsRepository()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(kind: AnalysisKind = AnalysisKind.Calendar, id: String = "e1") =
        SavedItemDetailViewModel(repository, kind, id)

    @Test
    fun `the item is read once, from the route its kind names`() = runTest {
        repository.itemResult = AppResult.Success(SavedItemFixtures.event("e1"))

        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(listOf(AnalysisKind.Calendar to "e1"), repository.readItems)
        assertEquals("e1", viewModel.uiState.value.item?.id)
        assertFalse(viewModel.uiState.value.loading)
    }

    @Test
    fun `a vocabulary item is read from the vocabulary route`() = runTest {
        repository.itemResult = AppResult.Success(SavedItemFixtures.word("w1"))

        viewModel(AnalysisKind.Vocabulary, "w1")
        advanceUntilIdle()

        assertEquals(listOf(AnalysisKind.Vocabulary to "w1"), repository.readItems)
    }

    /**
     * Every read rotates the screenshot token, so a screen that reloaded on its own would kill the
     * token the image it is already showing was loaded with. Retry is the only second read.
     */
    @Test
    fun `retry reads again`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(1, repository.readItems.size)

        repository.itemResult = AppResult.Success(SavedItemFixtures.event("e1"))
        viewModel.reload()
        advanceUntilIdle()

        assertEquals(2, repository.readItems.size)
        assertEquals("e1", viewModel.uiState.value.item?.id)
    }

    @Test
    fun `a missing item is reported with the backend's own error`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        val error = viewModel.uiState.value.error as DomainError.Api
        assertEquals(404, error.status)
        assertEquals(null, viewModel.uiState.value.item)
    }

    @Test
    fun `the screenshot starts hidden and toggles`() = runTest {
        repository.itemResult = AppResult.Success(SavedItemFixtures.event("e1"))
        val viewModel = viewModel()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.showScreenshot)
        viewModel.toggleScreenshot()
        assertTrue(viewModel.uiState.value.showScreenshot)
        viewModel.toggleScreenshot()
        assertFalse(viewModel.uiState.value.showScreenshot)
    }

    @Test
    fun `a delete reports that the item is gone`() = runTest {
        val item = SavedItemFixtures.event("e1")
        repository.itemResult = AppResult.Success(item)
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.events.test {
            viewModel.delete()
            advanceUntilIdle()
            assertEquals(SavedItemDeleted, awaitItem())
        }
        assertEquals(listOf(item), repository.deletedItems)
    }

    /** The calendar event would not go, so the item that names it is kept and the screen says so. */
    @Test
    fun `a failed delete keeps the item on screen`() = runTest {
        repository.itemResult = AppResult.Success(SavedItemFixtures.event("e1"))
        repository.deleteFailure = DomainError.CalendarPermissionRequired
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.delete()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(DomainError.CalendarPermissionRequired, state.error)
        assertEquals("e1", state.item?.id)
        assertFalse(state.busy)
    }

    /** Nothing to delete yet, so the button cannot fire a request against a null item. */
    @Test
    fun `deleting before the item has loaded does nothing`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.delete()
        advanceUntilIdle()

        assertEquals(emptyList<Any>(), repository.deletedItems)
    }
}
