@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.data.library

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.testing.FakeAndroidCalendars
import com.dong.remna.core.testing.FakeAnkiDroid
import com.dong.remna.core.testing.FakeConnectivityChecker
import com.dong.remna.core.testing.FakeRemnaApi
import com.dong.remna.core.testing.FakeSelectedCalendarStore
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
import kotlin.time.ExperimentalTime

class DefaultSavedItemsRepositoryTest {

    private val journal = TestJournal()
    private val api = FakeRemnaApi(journal)
    private val calendars = FakeAndroidCalendars(journal)
    private val anki = FakeAnkiDroid(journal)
    private val selectedCalendar = FakeSelectedCalendarStore()
    private val connectivity = FakeConnectivityChecker()

    /**
     * An extension on [TestScope] so the repository runs on the test's own scheduler. A fresh
     * `StandardTestDispatcher()` would carry a second one, and `runTest` rejects that.
     */
    private fun TestScope.repository() = DefaultSavedItemsRepository(
        api = api,
        calendars = calendars,
        anki = anki,
        selectedCalendar = selectedCalendar,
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

    @Test
    fun `a saved place is in the list with the other kinds`() = runTest {
        api.itemList = listOf(
            SavedItemFixtures.envelope(SavedItemFixtures.placeDto("p1")),
            event("e1"),
            word("w1"),
        )
        val repository = repository()

        assertTrue(repository.refresh() is AppResult.Success)

        assertEquals(listOf("p1", "e1", "w1"), repository.items.value.map { it.id })
        assertTrue(repository.items.value.first() is SavedItem.Place)
    }

    @Test
    fun `a saved contact is in the list, and deleting it is one call`() = runTest {
        api.itemList = listOf(SavedItemFixtures.envelope(SavedItemFixtures.contactDto("c1")), word("w1"))
        val repository = repository()
        repository.refresh()
        val contact = repository.items.value.first()
        assertTrue(contact is SavedItem.Contact)

        // Remnas cannot know if the contact is in the Contacts app, so it removes nothing there.
        assertTrue(repository.delete(contact) is AppResult.Success)

        assertEquals(listOf("c1"), api.deletedItemIds)
        assertEquals(listOf("w1"), repository.items.value.map { it.id })
    }

    @Test
    fun `a saved note is in the list, and deleting it is one call`() = runTest {
        api.itemList = listOf(SavedItemFixtures.envelope(SavedItemFixtures.noteDto("n1")), word("w1"))
        val repository = repository()
        repository.refresh()
        val note = repository.items.value.first()
        assertTrue(note is SavedItem.Note)

        // Remnas cannot know if the note is in a notes app, so it removes nothing there.
        assertTrue(repository.delete(note) is AppResult.Success)

        assertEquals(emptyList<String>(), calendars.deletedEventIds)
        assertEquals(listOf("n1"), api.deletedItemIds)
        assertEquals(listOf("w1"), repository.items.value.map { it.id })
    }

    /** A backend that has gained a kind must still open in an app that predates it. */
    @Test
    fun `an item of an unknown kind is skipped`() = runTest {
        api.itemList = listOf(event("e1"), word("p1").copy(kind = "recipe"), word("w1"))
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
        api.itemsById = mapOf("p1" to word("p1").copy(kind = "recipe"))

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

    /** Remnas wrote nothing to the map app, so there is nothing to remove on the phone. */
    @Test
    fun `deleting a place is one call`() = runTest {
        api.itemList = listOf(SavedItemFixtures.envelope(SavedItemFixtures.placeDto("p1")))
        val repository = repository()
        repository.refresh()

        val result = repository.delete(repository.items.value.single())

        assertTrue(result is AppResult.Success)
        assertEquals(emptyList<String>(), calendars.deletedEventIds)
        assertEquals(listOf("p1"), api.deletedItemIds)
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

    // Send to Anki

    private val deckId = FakeAnkiDroid.ENGLISH.id

    /** The note comes first: the backend must never hear of a note that does not exist. */
    @Test
    fun `sending a word adds the note, then links it`() = runTest {
        val repository = repository()
        val word = SavedItemFixtures.word("w1", term = "ephemeral")

        val result = repository.sendToAnki(word, deckId)

        assertEquals(word.copy(ankiNoteId = FakeAnkiDroid.NOTE_ID), (result as AppResult.Success).data)
        assertEquals(listOf(deckId to word), anki.addedWords)
        assertEquals(listOf("w1" to FakeAnkiDroid.NOTE_ID), api.linkedAnkiNotes)
        assertTrue(journal.happenedInOrder("addWord", "linkAnkiNote"))
    }

    /** Home and Library read the same list, so they show the word as sent with no reload. */
    @Test
    fun `the list shows the note id after a send`() = runTest {
        api.itemList = listOf(word("w1"), word("w2"), event("e1"))
        val repository = repository()
        repository.refresh()
        val word = repository.items.value.first { it.id == "w1" } as SavedItem.Word

        repository.sendToAnki(word, deckId)

        val notes = repository.items.value.associate { it.id to (it as? SavedItem.Word)?.ankiNoteId }
        assertEquals(mapOf("w1" to FakeAnkiDroid.NOTE_ID, "w2" to null, "e1" to null), notes)
    }

    @Test
    fun `a linked word whose note still exists is not sent again`() = runTest {
        val repository = repository()
        val word = SavedItemFixtures.word("w1").copy(ankiNoteId = "77")

        val result = repository.sendToAnki(word, deckId)

        assertEquals(word, (result as AppResult.Success).data)
        assertEquals(listOf("77"), anki.checkedNoteIds)
        assertEquals(emptyList<Pair<Long, SavedItem.Word>>(), anki.addedWords)
        assertEquals(emptyList<Pair<String, String>>(), api.linkedAnkiNotes)
    }

    /** The user deleted the note in Anki. The new note id replaces the old one on the server. */
    @Test
    fun `a linked word whose note is gone is sent again`() = runTest {
        anki.hasNoteResult = AppResult.Success(false)
        val repository = repository()
        val word = SavedItemFixtures.word("w1").copy(ankiNoteId = "77")

        val result = repository.sendToAnki(word, deckId)

        assertEquals(FakeAnkiDroid.NOTE_ID, (result as AppResult.Success).data.ankiNoteId)
        assertEquals(listOf("w1" to FakeAnkiDroid.NOTE_ID), api.linkedAnkiNotes)
    }

    /** "Not known" is not "gone": a second card would be worse than a missing one. */
    @Test
    fun `a linked word stays linked when AnkiDroid cannot say if the note exists`() = runTest {
        anki.hasNoteResult = AppResult.Failure(DomainError.AnkiUnavailable)
        val repository = repository()
        val word = SavedItemFixtures.word("w1").copy(ankiNoteId = "77")

        val result = repository.sendToAnki(word, deckId)

        assertEquals(word, (result as AppResult.Success).data)
        assertEquals(emptyList<Pair<Long, SavedItem.Word>>(), anki.addedWords)
    }

    @Test
    fun `a failed Anki write never calls the server`() = runTest {
        anki.addResult = AppResult.Failure(DomainError.AnkiDeckMissing)
        val repository = repository()

        val result = repository.sendToAnki(SavedItemFixtures.word("w1"), deckId)

        assertEquals(DomainError.AnkiDeckMissing, (result as AppResult.Failure).error)
        assertEquals(emptyList<Pair<String, String>>(), api.linkedAnkiNotes)
    }

    /**
     * The note is in Anki and the server does not know it. The word stays unlinked, so the user can
     * send it again, and that second send links the note AnkiDroid finds (the fake answers the same
     * note id, as the real one does for a word it has already).
     */
    @Test
    fun `a failed link leaves the cached row unlinked, and the next send repairs it`() = runTest {
        api.itemList = listOf(word("w1"))
        val repository = repository()
        repository.refresh()
        val word = repository.items.value.single() as SavedItem.Word
        api.linkAnkiNoteFailure = FakeRemnaApi.httpError(500, """{"message":"boom"}""")

        assertTrue(repository.sendToAnki(word, deckId) is AppResult.Failure)
        assertEquals(null, (repository.items.value.single() as SavedItem.Word).ankiNoteId)

        api.linkAnkiNoteFailure = null
        val second = repository.sendToAnki(word, deckId)

        assertEquals(FakeAnkiDroid.NOTE_ID, (second as AppResult.Success).data.ankiNoteId)
        assertEquals(FakeAnkiDroid.NOTE_ID, (repository.items.value.single() as SavedItem.Word).ankiNoteId)
    }

    /** Another saved word has this note already. The screen shows the backend's own sentence. */
    @Test
    fun `a note that another word has keeps the backend's own message`() = runTest {
        val message = "Anki already has this word from another saved word."
        api.linkAnkiNoteFailure =
            FakeRemnaApi.httpError(409, """{"code":"ANKI_NOTE_ALREADY_LINKED","message":"$message"}""")
        val repository = repository()

        val result = repository.sendToAnki(SavedItemFixtures.word("w1"), deckId)

        val error = (result as AppResult.Failure).error as DomainError.Api
        assertEquals("ANKI_NOTE_ALREADY_LINKED", error.code)
        assertEquals(message, error.message)
    }

    @Test
    fun `offline after the note was added is reported as offline`() = runTest {
        connectivity.online = false
        api.linkAnkiNoteFailure = java.io.IOException("no route")
        val repository = repository()

        val result = repository.sendToAnki(SavedItemFixtures.word("w1"), deckId)

        assertEquals(DomainError.Network, (result as AppResult.Failure).error)
    }

    // Add to calendar

    /** The event comes first: the backend must never hear of an event that does not exist. */
    @Test
    fun `adding a task writes the event, then links it`() = runTest {
        val repository = repository()
        val task = SavedItemFixtures.task("t1")

        val result = repository.addToCalendar(task)

        assertEquals(task.copy(calendarEventId = "event-1"), (result as AppResult.Success).data)
        assertEquals(listOf("t1" to "event-1"), api.linkedCalendarEvents)
        assertTrue(journal.happenedInOrder("createEvent", "linkCalendarEvent"))
    }

    /** The calendar events use: the one the user chose last, else the first, the primary one. */
    @Test
    fun `the event goes into the remembered calendar, else the primary one`() = runTest {
        repository().addToCalendar(SavedItemFixtures.reminder("r1"))
        selectedCalendar.write("2")
        repository().addToCalendar(SavedItemFixtures.reminder("r2"))

        assertEquals(listOf("1", "2"), calendars.createdEvents.map { it.first })
    }

    /** No event may stay that Remnas cannot find later. */
    @Test
    fun `a failed link deletes the event it just wrote`() = runTest {
        api.linkCalendarEventFailure = FakeRemnaApi.httpError(500, """{"message":"boom"}""")
        val repository = repository()

        val result = repository.addToCalendar(SavedItemFixtures.task("t1"))

        assertTrue(result is AppResult.Failure)
        assertEquals(listOf("event-1"), calendars.deletedEventIds)
        assertTrue(journal.happenedInOrder("createEvent", "linkCalendarEvent"))
        assertTrue(journal.happenedInOrder("linkCalendarEvent", "deleteEvent"))
    }

    @Test
    fun `an item whose event still exists is not added again`() = runTest {
        calendars.existingEvents += "77"
        val repository = repository()
        val task = SavedItemFixtures.task("t1", calendarEventId = "77")

        val result = repository.addToCalendar(task)

        assertEquals(task, (result as AppResult.Success).data)
        assertEquals(emptyList<Pair<String, Any>>(), calendars.createdEvents)
    }

    /** The user deleted the event in the calendar. The new event id replaces the old one. */
    @Test
    fun `an item whose event is gone is added again`() = runTest {
        val repository = repository()

        val result = repository.addToCalendar(SavedItemFixtures.reminder("r1", calendarEventId = "77"))

        assertEquals("event-1", ((result as AppResult.Success).data as SavedItem.Reminder).calendarEventId)
        assertEquals(listOf("r1" to "event-1"), api.linkedCalendarEvents)
    }

    @Test
    fun `a failed calendar write never calls the server`() = runTest {
        calendars.createResult = AppResult.Failure(DomainError.CalendarWriteFailed)
        val repository = repository()

        val result = repository.addToCalendar(SavedItemFixtures.task("t1"))

        assertEquals(DomainError.CalendarWriteFailed, (result as AppResult.Failure).error)
        assertEquals(emptyList<Pair<String, String>>(), api.linkedCalendarEvents)
    }

    @Test
    fun `a task with no due date writes nothing`() = runTest {
        val result = repository().addToCalendar(SavedItemFixtures.task("t1", dueDate = null, dueTime = null))

        assertTrue(result is AppResult.Failure)
        assertEquals(emptyList<Pair<String, Any>>(), calendars.createdEvents)
    }

    @Test
    fun `the check removes the id of an event the user deleted, and keeps one that exists`() = runTest {
        calendars.existingEvents += "77"
        val repository = repository()

        val kept = repository.checkCalendarEvent(SavedItemFixtures.task("t1", calendarEventId = "77"))
        val cleared = repository.checkCalendarEvent(SavedItemFixtures.task("t2", calendarEventId = "78"))

        assertEquals("77", ((kept as AppResult.Success).data as SavedItem.Task).calendarEventId)
        assertEquals(null, ((cleared as AppResult.Success).data as SavedItem.Task).calendarEventId)
    }

    /** The same order as for a saved event: the event id lives only on the item. */
    @Test
    fun `deleting a task removes its calendar event before the item`() = runTest {
        val repository = repository()

        val result = repository.delete(SavedItemFixtures.task("t1", calendarEventId = "77"))

        assertTrue(result is AppResult.Success)
        assertEquals(listOf("77"), calendars.deletedEventIds)
        assertTrue(journal.happenedInOrder("deleteEvent", "deleteItem"))
    }

    @Test
    fun `deleting a reminder with no calendar event is one call`() = runTest {
        val result = repository().delete(SavedItemFixtures.reminder("r1"))

        assertTrue(result is AppResult.Success)
        assertEquals(emptyList<String>(), calendars.deletedEventIds)
        assertEquals(listOf("r1"), api.deletedItemIds)
    }
}
