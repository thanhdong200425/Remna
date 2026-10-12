package com.dong.remna.feature.library.ui.detail

import app.cash.turbine.test
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.testing.FakeAndroidCalendars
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

    private val calendars = FakeAndroidCalendars()

    private fun viewModel(id: String = "e1") = SavedItemDetailViewModel(repository, calendars, id)

    @Test
    fun `the item is read once, by its id`() = runTest {
        repository.itemResult = AppResult.Success(SavedItemFixtures.event("e1"))

        val viewModel = viewModel()
        advanceUntilIdle()

        assertEquals(listOf("e1"), repository.readItemIds)
        assertEquals("e1", viewModel.uiState.value.item?.id)
        assertFalse(viewModel.uiState.value.loading)
    }

    @Test
    fun `a vocabulary item is read the same way`() = runTest {
        repository.itemResult = AppResult.Success(SavedItemFixtures.word("w1"))

        val viewModel = viewModel("w1")
        advanceUntilIdle()

        assertEquals(listOf("w1"), repository.readItemIds)
        assertEquals("w1", viewModel.uiState.value.item?.id)
    }

    /** The screen starts the other app and reports the result. No app is a message, not a crash. */
    @Test
    fun `a hand-off no app can take shows the reason and keeps the item`() = runTest {
        repository.itemResult = AppResult.Success(SavedItemFixtures.event("e1"))
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.onHandOffResult(opened = false)

        assertEquals(DomainError.NoAppForHandOff, viewModel.uiState.value.error)
        assertEquals("e1", viewModel.uiState.value.item?.id)
        assertFalse(viewModel.uiState.value.busy)
    }

    @Test
    fun `a hand-off that works clears an earlier error`() = runTest {
        repository.itemResult = AppResult.Success(SavedItemFixtures.event("e1"))
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.onHandOffResult(opened = false)

        viewModel.onHandOffResult(opened = true)

        assertEquals(null, viewModel.uiState.value.error)
    }

    /**
     * Every read rotates the screenshot token, so a screen that reloaded on its own would kill the
     * token the image it is already showing was loaded with. Retry is the only second read.
     */
    @Test
    fun `retry reads again`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(1, repository.readItemIds.size)

        repository.itemResult = AppResult.Success(SavedItemFixtures.event("e1"))
        viewModel.reload()
        advanceUntilIdle()

        assertEquals(2, repository.readItemIds.size)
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

    // Add to calendar

    @Test
    fun `add to calendar shows the item with its event`() = runTest {
        repository.itemResult = AppResult.Success(SavedItemFixtures.task("t1"))
        val viewModel = viewModel("t1")
        advanceUntilIdle()

        assertTrue(viewModel.addToCalendar())
        advanceUntilIdle()

        val task = viewModel.uiState.value.item as SavedItem.Task
        assertEquals(FakeSavedItemsRepository.CALENDAR_EVENT_ID, task.calendarEventId)
        assertFalse(viewModel.uiState.value.busy)
    }

    /** The screen asks for the permission, and the answer goes on from there. */
    @Test
    fun `with no calendar permission the screen must ask first`() = runTest {
        calendars.permissionGranted = false
        repository.itemResult = AppResult.Success(SavedItemFixtures.task("t1"))
        val viewModel = viewModel("t1")
        advanceUntilIdle()

        assertFalse(viewModel.addToCalendar())
        assertEquals(emptyList<Any>(), repository.addedToCalendar)

        calendars.permissionGranted = true
        viewModel.onCalendarPermissionResult(granted = true, canAskAgain = false)
        advanceUntilIdle()
        assertEquals(1, repository.addedToCalendar.size)
    }

    @Test
    fun `a refused permission says if Android can ask again`() = runTest {
        repository.itemResult = AppResult.Success(SavedItemFixtures.reminder("r1"))
        val viewModel = viewModel("r1")
        advanceUntilIdle()

        viewModel.onCalendarPermissionResult(granted = false, canAskAgain = true)
        assertEquals(CalendarAccess.Denied, viewModel.uiState.value.calendarAccess)

        viewModel.onCalendarPermissionResult(granted = false, canAskAgain = false)
        assertEquals(CalendarAccess.Blocked, viewModel.uiState.value.calendarAccess)
    }

    /** Kept apart from `error`: the scaffold would read a calendar failure there as a failed delete. */
    @Test
    fun `a failed add to calendar is a calendar error, not a delete error`() = runTest {
        repository.itemResult = AppResult.Success(SavedItemFixtures.task("t1"))
        repository.addToCalendarResult = AppResult.Failure(DomainError.CalendarWriteFailed)
        val viewModel = viewModel("t1")
        advanceUntilIdle()

        viewModel.addToCalendar()
        advanceUntilIdle()

        assertEquals(DomainError.CalendarWriteFailed, viewModel.uiState.value.calendarError)
        assertEquals(null, viewModel.uiState.value.error)
    }

    /** The user deleted the event in the calendar app. "Add to calendar" comes back. */
    @Test
    fun `the check on resume shows an event that is gone`() = runTest {
        repository.itemResult = AppResult.Success(SavedItemFixtures.task("t1", calendarEventId = "77"))
        repository.checkCalendarResult = AppResult.Success(SavedItemFixtures.task("t1"))
        val viewModel = viewModel("t1")
        advanceUntilIdle()

        viewModel.checkCalendarEvent()
        advanceUntilIdle()

        val task = viewModel.uiState.value.item as SavedItem.Task
        assertEquals(null, task.calendarEventId)
    }
}
