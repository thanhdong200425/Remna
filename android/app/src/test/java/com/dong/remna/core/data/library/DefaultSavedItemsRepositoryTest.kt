package com.dong.remna.core.data.library

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.testing.FakeAndroidCalendars
import com.dong.remna.core.testing.FakeConnectivityChecker
import com.dong.remna.core.testing.FakeRemnaApi
import com.dong.remna.core.testing.SavedItemFixtures
import com.dong.remna.core.testing.TestJournal
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultSavedItemsRepositoryTest {

    private val journal = TestJournal()
    private val api = FakeRemnaApi(journal)
    private val calendars = FakeAndroidCalendars(journal)
    private val connectivity = FakeConnectivityChecker()

    /**
     * An extension on [TestScope] so the repository runs on the test's own scheduler. A fresh
     * `StandardTestDispatcher()` would carry a second one, and `runTest` rejects that.
     */
    private fun TestScope.repository() = DefaultSavedItemsRepository(
        api = api,
        calendars = calendars,
        mapper = SavedItemMapper("http://host:3001/api/"),
        connectivity = connectivity,
        ioDispatcher = StandardTestDispatcher(testScheduler),
    )

    // Refresh

    @Test
    fun `refresh merges both lists newest first`() = runTest {
        api.calendarItemList = listOf(SavedItemFixtures.eventDto("e1", createdAt = "2026-09-01T00:00:00.000Z"))
        api.vocabularyItemList = listOf(SavedItemFixtures.wordDto("w1", createdAt = "2026-09-02T00:00:00.000Z"))
        val repository = repository()

        assertTrue(repository.refresh() is AppResult.Success)

        assertEquals(listOf("w1", "e1"), repository.items.value.map { it.id })
    }

    /** Half a library reads as items having been deleted, so a partial answer is not published. */
    @Test
    fun `a failed vocabulary list leaves the cache alone`() = runTest {
        api.calendarItemList = listOf(SavedItemFixtures.eventDto("e1"))
        api.vocabularyItemList = listOf(SavedItemFixtures.wordDto("w1"))
        val repository = repository()
        repository.refresh()

        val loaded = repository.items.value.map { it.id }

        api.listVocabularyFailure = FakeRemnaApi.httpError(500, """{"message":"boom"}""")
        val result = repository.refresh()

        assertTrue(result is AppResult.Failure)
        assertEquals(loaded, repository.items.value.map { it.id })
    }

    @Test
    fun `a failed calendar list leaves the cache alone`() = runTest {
        val repository = repository()
        api.listCalendarFailure = FakeRemnaApi.httpError(500, """{"message":"boom"}""")

        assertTrue(repository.refresh() is AppResult.Failure)
        assertEquals(emptyList<SavedItem>(), repository.items.value)
    }

    @Test
    fun `offline is reported as offline`() = runTest {
        connectivity.online = false
        api.listCalendarFailure = java.io.IOException("no route")
        val repository = repository()

        val result = repository.refresh()

        assertEquals(DomainError.Network, (result as AppResult.Failure).error)
    }

    // One item

    @Test
    fun `reading one item returns it with its screenshot token`() = runTest {
        val access = ScreenshotAccessDto("/api/calendar-items/e1/screenshot", "token-1")
        api.calendarItemsById = mapOf("e1" to SavedItemFixtures.eventDto("e1", screenshot = access))

        val result = repository().item(AnalysisKind.Calendar, "e1")

        val item = (result as AppResult.Success).data
        assertEquals("http://host:3001/api/calendar-items/e1/screenshot", item.screenshot?.url)
        assertEquals("token-1", item.screenshot?.accessToken)
    }

    @Test
    fun `an item that is gone keeps the backend's own message`() = runTest {
        val result = repository().item(AnalysisKind.Calendar, "missing")

        val error = (result as AppResult.Failure).error as DomainError.Api
        assertEquals(404, error.status)
        assertEquals("CALENDAR_ITEM_NOT_FOUND", error.code)
    }

    @Test
    fun `a vocabulary read uses the vocabulary route`() = runTest {
        api.vocabularyItemsById = mapOf("w1" to SavedItemFixtures.wordDto("w1", term = "ubiquitous"))

        val result = repository().item(AnalysisKind.Vocabulary, "w1")

        assertEquals("ubiquitous", ((result as AppResult.Success).data as SavedItem.Word).term)
    }

    // Delete

    /**
     * The order is the point. The event id lives only on the item being deleted, so deleting the
     * item first and then failing would leave the event in the calendar with nothing to find it.
     */
    @Test
    fun `deleting an event removes the Android event before the item`() = runTest {
        api.calendarItemList = listOf(SavedItemFixtures.eventDto("e1"))
        val repository = repository()
        repository.refresh()

        val result = repository.delete(repository.items.value.single())

        assertTrue(result is AppResult.Success)
        assertTrue(journal.happenedInOrder("deleteEvent", "deleteCalendarItem"))
        assertEquals(listOf("event-e1"), calendars.deletedEventIds)
        assertEquals(listOf("e1"), api.deletedCalendarItemIds)
    }

    @Test
    fun `a successful delete drops the row from the cache`() = runTest {
        api.calendarItemList = listOf(SavedItemFixtures.eventDto("e1"), SavedItemFixtures.eventDto("e2"))
        val repository = repository()
        repository.refresh()

        repository.delete(repository.items.value.first { it.id == "e1" })

        assertEquals(listOf("e2"), repository.items.value.map { it.id })
    }

    /** The item is the only remaining way to reach that event, so it is kept. */
    @Test
    fun `a failed Android delete keeps the item and never calls the server`() = runTest {
        api.calendarItemList = listOf(SavedItemFixtures.eventDto("e1"))
        val repository = repository()
        repository.refresh()
        calendars.deleteResult = AppResult.Failure(DomainError.CalendarPermissionRequired)

        val result = repository.delete(repository.items.value.single())

        assertEquals(DomainError.CalendarPermissionRequired, (result as AppResult.Failure).error)
        assertEquals(emptyList<String>(), api.deletedCalendarItemIds)
        assertEquals(listOf("e1"), repository.items.value.map { it.id })
    }

    @Test
    fun `a failed server delete keeps the row`() = runTest {
        api.calendarItemList = listOf(SavedItemFixtures.eventDto("e1"))
        val repository = repository()
        repository.refresh()
        api.deleteCalendarItemFailure = FakeRemnaApi.httpError(500, """{"message":"boom"}""")

        val result = repository.delete(repository.items.value.single())

        assertTrue(result is AppResult.Failure)
        assertEquals(listOf("e1"), repository.items.value.map { it.id })
    }

    /** No Android event behind a word, so nothing touches the calendar. */
    @Test
    fun `deleting a word is one call`() = runTest {
        api.vocabularyItemList = listOf(SavedItemFixtures.wordDto("w1"))
        val repository = repository()
        repository.refresh()

        val result = repository.delete(repository.items.value.single())

        assertTrue(result is AppResult.Success)
        assertEquals(emptyList<String>(), calendars.deletedEventIds)
        assertEquals(listOf("w1"), api.deletedVocabularyItemIds)
    }

    /**
     * The backend answers 204 for an id it has never seen, so a delete of something already gone
     * looks exactly like a normal one. The caller must not try to tell them apart.
     */
    @Test
    fun `deleting an item the server no longer has is a success`() = runTest {
        val repository = repository()

        val result = repository.delete(SavedItemFixtures.word("gone"))

        assertTrue(result is AppResult.Success)
    }
}
