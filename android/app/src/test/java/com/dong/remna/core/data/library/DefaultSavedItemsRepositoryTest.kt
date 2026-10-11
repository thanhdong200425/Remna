package com.dong.remna.core.data.library

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.testing.FakeAndroidCalendars
import com.dong.remna.core.testing.FakeConnectivityChecker
import com.dong.remna.core.testing.FakeRemnaApi
import com.dong.remna.core.testing.SavedItemFixtures
import com.dong.remna.core.testing.TestJournal
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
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
        mapper = SavedItemMapper("http://host:3001/api/", SavedItemFixtures.JSON),
        connectivity = connectivity,
        ioDispatcher = StandardTestDispatcher(testScheduler),
    )

    // Refresh

    private fun event(id: String, createdAt: String = "2026-09-04T00:00:00.000Z") =
        SavedItemFixtures.envelope(SavedItemFixtures.eventDto(id, createdAt = createdAt))

    private fun word(id: String, createdAt: String = "2026-09-03T00:00:00.000Z") =
        SavedItemFixtures.envelope(SavedItemFixtures.wordDto(id, createdAt = createdAt))

    /** The server already sorts across kinds, so the client publishes the order it was given. */
    @Test
    fun `refresh loads every kind in one request, in the server's order`() = runTest {
        api.itemList =
            listOf(
                word("w1", createdAt = "2026-09-02T00:00:00.000Z"),
                event("e1", createdAt = "2026-09-01T00:00:00.000Z"),
            )
        val repository = repository()

        assertTrue(repository.refresh() is AppResult.Success)

        assertEquals(listOf("w1", "e1"), repository.items.value.map { it.id })
        assertEquals(1, api.listCalls)
    }

    /**
     * The request of user A is still on the way when A signs out. Its answer is A's list, and the
     * next user must never see it.
     */
    @Test
    fun `a refresh that answers after clear does not publish its list`() = runTest {
        api.itemList = listOf(word("w1"), event("e1"))
        api.listGate = CompletableDeferred()
        val repository = repository()
        val refresh = async { repository.refresh() }
        runCurrent()

        repository.clear()
        api.listGate?.complete(Unit)

        assertTrue(refresh.await() is AppResult.Success)
        assertEquals(emptyList<String>(), repository.items.value.map { it.id })
    }

    @Test
    fun `a refresh that starts after clear publishes its list`() = runTest {
        api.itemList = listOf(word("w1"))
        val repository = repository()
        repository.clear()

        repository.refresh()

        assertEquals(listOf("w1"), repository.items.value.map { it.id })
    }

    /** For the end of a session: the next user must not see this list. */
    @Test
    fun `clear empties the list without a request`() = runTest {
        api.itemList = listOf(word("w1"), event("e1"))
        val repository = repository()
        repository.refresh()

        repository.clear()

        assertEquals(emptyList<String>(), repository.items.value.map { it.id })
        assertEquals(1, api.listCalls)
    }

    /** An empty library reads as items having been deleted, so a failed answer is not published. */
    @Test
    fun `a failed refresh leaves the cache alone`() = runTest {
        api.itemList = listOf(event("e1"), word("w1"))
        val repository = repository()
        repository.refresh()

        val loaded = repository.items.value.map { it.id }

        api.listFailure = FakeRemnaApi.httpError(500, """{"message":"boom"}""")
        val result = repository.refresh()

        assertTrue(result is AppResult.Failure)
        assertEquals(loaded, repository.items.value.map { it.id })
    }

    /** A backend that has gained a kind must still open in an app that predates it. */
    @Test
    fun `an item of an unknown kind is skipped`() = runTest {
        api.itemList = listOf(event("e1"), word("p1").copy(kind = "place"), word("w1"))
        val repository = repository()

        assertTrue(repository.refresh() is AppResult.Success)

        assertEquals(listOf("e1", "w1"), repository.items.value.map { it.id })
    }

    /**
     * A known kind with a body that does not match is a contract break. It fails the refresh as a
     * whole rather than crash the app or publish a list with a row missing.
     */
    @Test
    fun `a body that does not parse is a failure, not a crash`() = runTest {
        api.itemList = listOf(event("e1"))
        val repository = repository()
        repository.refresh()

        api.itemList = listOf(event("e1"), word("w1").copy(kind = "calendar"))
        val result = repository.refresh()

        assertTrue((result as AppResult.Failure).error is DomainError.Unknown)
        assertEquals(listOf("e1"), repository.items.value.map { it.id })
    }

    @Test
    fun `offline is reported as offline`() = runTest {
        connectivity.online = false
        api.listFailure = java.io.IOException("no route")
        val repository = repository()

        val result = repository.refresh()

        assertEquals(DomainError.Network, (result as AppResult.Failure).error)
    }

    // One item

    @Test
    fun `reading one item returns it with its screenshot token`() = runTest {
        val access = ScreenshotAccessDto("/api/items/e1/screenshot", "token-1")
        api.itemsById = mapOf("e1" to SavedItemFixtures.envelope(SavedItemFixtures.eventDto("e1", screenshot = access)))

        val result = repository().item("e1")

        val item = (result as AppResult.Success).data
        assertEquals("http://host:3001/api/items/e1/screenshot", item.screenshot?.url)
        assertEquals("token-1", item.screenshot?.accessToken)
    }

    @Test
    fun `an item that is gone keeps the backend's own message`() = runTest {
        val result = repository().item("missing")

        val error = (result as AppResult.Failure).error as DomainError.Api
        assertEquals(404, error.status)
        assertEquals("ITEM_NOT_FOUND", error.code)
    }

    @Test
    fun `a vocabulary item is read from the same route`() = runTest {
        api.itemsById = mapOf("w1" to SavedItemFixtures.envelope(SavedItemFixtures.wordDto("w1", term = "ubiquitous")))

        val result = repository().item("w1")

        assertEquals("ubiquitous", ((result as AppResult.Success).data as SavedItem.Word).term)
        assertEquals(listOf("w1"), api.readItemIds)
    }

    /** There is no screen that could draw it, so the read fails instead of returning nothing. */
    @Test
    fun `reading an item of an unknown kind is a failure`() = runTest {
        api.itemsById = mapOf("p1" to word("p1").copy(kind = "place"))

        val result = repository().item("p1")

        assertTrue((result as AppResult.Failure).error is DomainError.Unknown)
    }

    // Delete

    /**
     * The order is the point. The event id lives only on the item being deleted, so deleting the
     * item first and then failing would leave the event in the calendar with nothing to find it.
     */
    @Test
    fun `deleting an event removes the Android event before the item`() = runTest {
        api.itemList = listOf(event("e1"))
        val repository = repository()
        repository.refresh()

        val result = repository.delete(repository.items.value.single())

        assertTrue(result is AppResult.Success)
        assertTrue(journal.happenedInOrder("deleteEvent", "deleteItem"))
        assertEquals(listOf("event-e1"), calendars.deletedEventIds)
        assertEquals(listOf("e1"), api.deletedItemIds)
    }

    @Test
    fun `a successful delete drops the row from the cache`() = runTest {
        api.itemList = listOf(event("e1"), event("e2"))
        val repository = repository()
        repository.refresh()

        repository.delete(repository.items.value.first { it.id == "e1" })

        assertEquals(listOf("e2"), repository.items.value.map { it.id })
    }

    /** The item is the only remaining way to reach that event, so it is kept. */
    @Test
    fun `a failed Android delete keeps the item and never calls the server`() = runTest {
        api.itemList = listOf(event("e1"))
        val repository = repository()
        repository.refresh()
        calendars.deleteResult = AppResult.Failure(DomainError.CalendarPermissionRequired)

        val result = repository.delete(repository.items.value.single())

        assertEquals(DomainError.CalendarPermissionRequired, (result as AppResult.Failure).error)
        assertEquals(emptyList<String>(), api.deletedItemIds)
        assertEquals(listOf("e1"), repository.items.value.map { it.id })
    }

    @Test
    fun `a failed server delete keeps the row`() = runTest {
        api.itemList = listOf(event("e1"))
        val repository = repository()
        repository.refresh()
        api.deleteItemFailure = FakeRemnaApi.httpError(500, """{"message":"boom"}""")

        val result = repository.delete(repository.items.value.single())

        assertTrue(result is AppResult.Failure)
        assertEquals(listOf("e1"), repository.items.value.map { it.id })
    }

    /** No Android event behind a word, so nothing touches the calendar. */
    @Test
    fun `deleting a word is one call`() = runTest {
        api.itemList = listOf(word("w1"))
        val repository = repository()
        repository.refresh()

        val result = repository.delete(repository.items.value.single())

        assertTrue(result is AppResult.Success)
        assertEquals(emptyList<String>(), calendars.deletedEventIds)
        assertEquals(listOf("w1"), api.deletedItemIds)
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
