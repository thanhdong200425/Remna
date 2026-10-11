@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.ui.anki

import app.cash.turbine.test
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.data.anki.InMemoryAnkiAutoSend
import com.dong.remna.core.domain.anki.AnkiAvailability
import com.dong.remna.core.domain.library.SavedItem
import com.dong.remna.core.testing.FakeAnkiDroid
import com.dong.remna.core.testing.FakeAnkiPreferences
import com.dong.remna.core.testing.FakeSavedItemsRepository
import com.dong.remna.core.testing.SavedItemFixtures
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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
import kotlin.time.ExperimentalTime

class AnkiViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    private val anki = FakeAnkiDroid()
    private val preferences = FakeAnkiPreferences()
    private val autoSend = InMemoryAnkiAutoSend()
    private val repository = FakeSavedItemsRepository()

    private val word: SavedItem.Word = SavedItemFixtures.word("w1", term = "ephemeral")

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(): AnkiViewModel =
        AnkiViewModel(anki, preferences, autoSend, repository).also { advanceUntilIdle() }

    /** A phone where the user set Anki up before: permission given, a deck remembered. */
    private fun ready(switchOn: Boolean = false) {
        anki.state = AnkiAvailability.Ready
        preferences.deck = FakeAnkiDroid.ENGLISH
        preferences.saveToAnki = switchOn
    }

    // --- the review screen: what it shows ----------------------------------------------------------

    @Test
    fun `the option is hidden when AnkiDroid is not installed`() = runTest {
        anki.state = AnkiAvailability.NotInstalled

        assertFalse(viewModel().uiState.value.optionVisible)
    }

    /** No install button would help here, and the review screen has no room to explain a setting. */
    @Test
    fun `the option is hidden when the AnkiDroid API is off`() = runTest {
        anki.state = AnkiAvailability.ApiOff

        assertFalse(viewModel().uiState.value.optionVisible)
    }

    @Test
    fun `the option shows before the permission is given, with the switch off`() = runTest {
        anki.state = AnkiAvailability.PermissionNeeded

        val state = viewModel().uiState.value

        assertTrue(state.optionVisible)
        assertFalse(state.switchOn)
    }

    @Test
    fun `a remembered on with the permission and a deck shows as on`() = runTest {
        ready(switchOn = true)

        val state = viewModel().uiState.value

        assertTrue(state.switchOn)
        assertEquals(FakeAnkiDroid.ENGLISH, state.deck)
    }

    /** Android took the permission back while the app was closed. The switch must not lie. */
    @Test
    fun `a remembered on shows as off when the permission is gone`() = runTest {
        ready(switchOn = true)
        anki.state = AnkiAvailability.PermissionNeeded

        assertFalse(viewModel().uiState.value.switchOn)
    }

    // --- the review screen: turning the switch on --------------------------------------------------

    @Test
    fun `turning the switch on asks for the permission first`() = runTest {
        anki.state = AnkiAvailability.PermissionNeeded
        val viewModel = viewModel()

        viewModel.events.test {
            viewModel.onSwitchChange(true)
            advanceUntilIdle()

            assertEquals(AnkiEvent.RequestPermission, awaitItem())
        }
        assertFalse(viewModel.uiState.value.switchOn)
        assertFalse(preferences.saveToAnki)
        assertEquals(0, anki.deckCalls)
    }

    @Test
    fun `a refused permission keeps the switch off and says why`() = runTest {
        anki.state = AnkiAvailability.PermissionNeeded
        val viewModel = viewModel()
        viewModel.onSwitchChange(true)

        viewModel.onPermissionResult(granted = false, canAskAgain = true)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(AnkiRefusal.Refused, state.refusal)
        assertFalse(state.switchOn)
        assertFalse(preferences.saveToAnki)
        assertNull(state.decks)
    }

    @Test
    fun `a permission Android no longer asks for is blocked`() = runTest {
        anki.state = AnkiAvailability.PermissionNeeded
        val viewModel = viewModel()
        viewModel.onSwitchChange(true)

        viewModel.onPermissionResult(granted = false, canAskAgain = false)
        advanceUntilIdle()

        assertEquals(AnkiRefusal.Blocked, viewModel.uiState.value.refusal)
    }

    @Test
    fun `a granted permission with no deck opens the deck list`() = runTest {
        anki.state = AnkiAvailability.PermissionNeeded
        val viewModel = viewModel()
        viewModel.onSwitchChange(true)

        anki.state = AnkiAvailability.Ready
        viewModel.onPermissionResult(granted = true, canAskAgain = false)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf(FakeAnkiDroid.DEFAULT, FakeAnkiDroid.ENGLISH), state.decks)
        assertNull(state.refusal)
        // Not on yet: without a deck there is nowhere to send a word.
        assertFalse(state.switchOn)
        assertFalse(preferences.saveToAnki)
    }

    @Test
    fun `picking a deck remembers it and turns the switch on`() = runTest {
        anki.state = AnkiAvailability.Ready
        val viewModel = viewModel()
        viewModel.onSwitchChange(true)
        advanceUntilIdle()

        viewModel.onDeckPicked(FakeAnkiDroid.ENGLISH)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.switchOn)
        assertNull(state.decks)
        assertEquals(FakeAnkiDroid.ENGLISH, preferences.deck)
        assertTrue(preferences.saveToAnki)
    }

    @Test
    fun `closing the deck list leaves the switch off`() = runTest {
        anki.state = AnkiAvailability.Ready
        val viewModel = viewModel()
        viewModel.onSwitchChange(true)
        advanceUntilIdle()

        viewModel.onDeckSheetDismiss()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNull(state.decks)
        assertFalse(state.switchOn)
        assertFalse(preferences.saveToAnki)
        assertNull(preferences.deck)
    }

    @Test
    fun `with the permission and a deck the switch turns on at once`() = runTest {
        ready()
        val viewModel = viewModel()

        viewModel.events.test {
            viewModel.onSwitchChange(true)
            advanceUntilIdle()
            expectNoEvents()
        }

        assertTrue(viewModel.uiState.value.switchOn)
        assertTrue(preferences.saveToAnki)
        assertEquals(0, anki.deckCalls)
    }

    @Test
    fun `turning the switch off is remembered and keeps the deck`() = runTest {
        ready(switchOn = true)
        val viewModel = viewModel()

        viewModel.onSwitchChange(false)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.switchOn)
        assertFalse(preferences.saveToAnki)
        assertEquals(FakeAnkiDroid.ENGLISH, preferences.deck)
    }

    /** AnkiDroid was never opened, so it has no collection to list decks from. */
    @Test
    fun `a deck list that cannot be read shows the reason and leaves the switch off`() = runTest {
        anki.state = AnkiAvailability.Ready
        anki.decksResult = AppResult.Failure(DomainError.AnkiWriteFailed)
        val viewModel = viewModel()

        viewModel.onSwitchChange(true)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(DomainError.AnkiWriteFailed, state.error)
        assertNull(state.decks)
        assertFalse(state.switchOn)
    }

    /** "Change" only changes the deck. It does not turn the switch on. */
    @Test
    fun `Change opens the deck list and only changes the deck`() = runTest {
        ready()
        val viewModel = viewModel()

        viewModel.onDeckClick()
        advanceUntilIdle()
        viewModel.onDeckPicked(FakeAnkiDroid.DEFAULT)
        advanceUntilIdle()

        assertEquals(FakeAnkiDroid.DEFAULT, viewModel.uiState.value.deck)
        assertEquals(FakeAnkiDroid.DEFAULT, preferences.deck)
        assertFalse(preferences.saveToAnki)
    }

    /** The user installed AnkiDroid, or gave the permission in the system settings, and came back. */
    @Test
    fun `coming back to the screen reads the state again`() = runTest {
        anki.state = AnkiAvailability.PermissionNeeded
        val viewModel = viewModel()
        viewModel.onSwitchChange(true)
        viewModel.onPermissionResult(granted = false, canAskAgain = false)
        advanceUntilIdle()

        ready(switchOn = true)
        viewModel.onResumed()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(AnkiAvailability.Ready, state.availability)
        assertNull(state.refusal)
        assertTrue(state.switchOn)
    }

    /**
     * The permission dialog closes: the screen resumes and the answer arrives at the same moment.
     * The resume started to read "off" before the user's "on" was written. It must not put that old
     * "off" back on screen after the switch turned on.
     */
    @Test
    fun `a resume that started before the switch turned on does not turn it off again`() = runTest {
        ready()
        val viewModel = viewModel()
        preferences.readGate = CompletableDeferred()

        viewModel.onResumed()
        advanceUntilIdle()
        viewModel.onSwitchChange(true)
        advanceUntilIdle()
        preferences.readGate?.complete(Unit)
        advanceUntilIdle()

        assertTrue(preferences.saveToAnki)
        assertTrue(viewModel.uiState.value.switchOn)
    }

    // --- the review screen: the save ---------------------------------------------------------------

    @Test
    fun `saving with the switch on marks the item`() = runTest {
        ready(switchOn = true)

        viewModel().onWordSaved("w1")

        assertTrue(autoSend.take("w1"))
    }

    @Test
    fun `saving with the switch off marks nothing`() = runTest {
        ready(switchOn = false)

        viewModel().onWordSaved("w1")

        assertFalse(autoSend.take("w1"))
    }

    /** The remembered value is on, but the switch shows off. What the user sees is what happens. */
    @Test
    fun `saving with a switch that shows off marks nothing`() = runTest {
        ready(switchOn = true)
        anki.state = AnkiAvailability.PermissionNeeded

        viewModel().onWordSaved("w1")

        assertFalse(autoSend.take("w1"))
    }

    // --- the word screen: a word that opens --------------------------------------------------------

    @Test
    fun `a linked word shows In Anki`() = runTest {
        ready()
        val viewModel = viewModel()

        viewModel.onWordLoaded(word.copy(ankiNoteId = "77"))
        advanceUntilIdle()

        assertEquals(AnkiSend.Sent, viewModel.uiState.value.send)
        assertEquals(listOf("77"), anki.checkedNoteIds)
        assertEquals(emptyList<Pair<SavedItem.Word, Long>>(), repository.sentWords)
    }

    /** The user deleted the note in Anki. */
    @Test
    fun `a linked word whose note is gone can be sent again`() = runTest {
        ready()
        anki.hasNoteResult = AppResult.Success(false)
        val viewModel = viewModel()

        viewModel.onWordLoaded(word.copy(ankiNoteId = "77"))
        advanceUntilIdle()
        assertEquals(AnkiSend.Idle, viewModel.uiState.value.send)

        viewModel.onSendClick()
        advanceUntilIdle()

        assertEquals(AnkiSend.Sent, viewModel.uiState.value.send)
        // The old note id is not sent along: the repository would only check it once more.
        assertEquals(listOf(word to FakeAnkiDroid.ENGLISH.id), repository.sentWords)
    }

    /** The user went to AnkiDroid, deleted the card, and came back to the same word screen. */
    @Test
    fun `coming back to a word whose note was deleted brings the button back`() = runTest {
        ready()
        val viewModel = viewModel()
        viewModel.onWordLoaded(word.copy(ankiNoteId = "77"))
        advanceUntilIdle()
        assertEquals(AnkiSend.Sent, viewModel.uiState.value.send)

        anki.hasNoteResult = AppResult.Success(false)
        viewModel.onResumed()
        advanceUntilIdle()

        assertEquals(AnkiSend.Idle, viewModel.uiState.value.send)
        assertEquals(listOf("77", "77"), anki.checkedNoteIds)
    }

    @Test
    fun `coming back to a word whose note still exists keeps In Anki`() = runTest {
        ready()
        val viewModel = viewModel()
        viewModel.onWordLoaded(word.copy(ankiNoteId = "77"))
        advanceUntilIdle()

        viewModel.onResumed()
        advanceUntilIdle()

        assertEquals(AnkiSend.Sent, viewModel.uiState.value.send)
    }

    /** A word sent on this screen is checked with the note id the send gave it. */
    @Test
    fun `coming back after a send checks the new note`() = runTest {
        ready()
        val viewModel = viewModel()
        viewModel.onWordLoaded(word)
        viewModel.onSendClick()
        advanceUntilIdle()

        viewModel.onResumed()
        advanceUntilIdle()

        assertEquals(listOf(FakeAnkiDroid.NOTE_ID), anki.checkedNoteIds)
        assertEquals(AnkiSend.Sent, viewModel.uiState.value.send)
    }

    /** No permission, or no AnkiDroid: "not known" is not "gone". */
    @Test
    fun `a linked word stays In Anki when AnkiDroid cannot say`() = runTest {
        anki.state = AnkiAvailability.PermissionNeeded
        anki.hasNoteResult = AppResult.Failure(DomainError.AnkiUnavailable)
        val viewModel = viewModel()

        viewModel.onWordLoaded(word.copy(ankiNoteId = "77"))
        advanceUntilIdle()

        assertEquals(AnkiSend.Sent, viewModel.uiState.value.send)
    }

    @Test
    fun `a just-saved word is sent once`() = runTest {
        ready(switchOn = true)
        autoSend.mark(word.id)
        val viewModel = viewModel()

        viewModel.onWordLoaded(word)
        advanceUntilIdle()
        // The screen calls again after a rotation.
        viewModel.onWordLoaded(word)
        advanceUntilIdle()

        assertEquals(listOf(word to FakeAnkiDroid.ENGLISH.id), repository.sentWords)
        assertEquals(AnkiSend.Sent, viewModel.uiState.value.send)
    }

    @Test
    fun `a word opened from the library is not sent by itself`() = runTest {
        ready(switchOn = true)
        val viewModel = viewModel()

        viewModel.events.test {
            viewModel.onWordLoaded(word)
            advanceUntilIdle()
            expectNoEvents()
        }

        assertEquals(emptyList<Pair<SavedItem.Word, Long>>(), repository.sentWords)
        assertEquals(AnkiSend.Idle, viewModel.uiState.value.send)
    }

    /** Nothing opens by itself: no dialog and no deck list without a tap. */
    @Test
    fun `a marked word is not sent by itself when the permission is gone`() = runTest {
        ready(switchOn = true)
        anki.state = AnkiAvailability.PermissionNeeded
        autoSend.mark(word.id)
        val viewModel = viewModel()

        viewModel.events.test {
            viewModel.onWordLoaded(word)
            advanceUntilIdle()
            expectNoEvents()
        }

        assertEquals(emptyList<Pair<SavedItem.Word, Long>>(), repository.sentWords)
        assertNull(viewModel.uiState.value.decks)
    }

    // --- the word screen: the button ---------------------------------------------------------------

    @Test
    fun `send with a deck sends at once and shows In Anki`() = runTest {
        ready()
        val viewModel = viewModel()
        viewModel.onWordLoaded(word)

        viewModel.onSendClick()
        advanceUntilIdle()

        assertEquals(listOf(word to FakeAnkiDroid.ENGLISH.id), repository.sentWords)
        assertEquals(AnkiSend.Sent, viewModel.uiState.value.send)
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun `send without AnkiDroid opens the install message`() = runTest {
        anki.state = AnkiAvailability.NotInstalled
        val viewModel = viewModel()
        viewModel.onWordLoaded(word)

        viewModel.events.test {
            viewModel.onSendClick()
            advanceUntilIdle()
            expectNoEvents()
        }

        assertTrue(viewModel.uiState.value.showInstallDialog)
        assertEquals(emptyList<Pair<SavedItem.Word, Long>>(), repository.sentWords)

        viewModel.onInstallDismiss()
        assertFalse(viewModel.uiState.value.showInstallDialog)
    }

    /** The screen shows the "API is off" text for this state. An install dialog would be wrong. */
    @Test
    fun `send with the API off opens nothing`() = runTest {
        anki.state = AnkiAvailability.ApiOff
        val viewModel = viewModel()
        viewModel.onWordLoaded(word)

        viewModel.events.test {
            viewModel.onSendClick()
            advanceUntilIdle()
            expectNoEvents()
        }

        val state = viewModel.uiState.value
        assertEquals(AnkiAvailability.ApiOff, state.availability)
        assertFalse(state.showInstallDialog)
        assertEquals(0, anki.deckCalls)
    }

    @Test
    fun `send asks for the permission, then for a deck, then sends`() = runTest {
        anki.state = AnkiAvailability.PermissionNeeded
        val viewModel = viewModel()
        viewModel.onWordLoaded(word)

        viewModel.events.test {
            viewModel.onSendClick()
            advanceUntilIdle()
            assertEquals(AnkiEvent.RequestPermission, awaitItem())
        }

        anki.state = AnkiAvailability.Ready
        viewModel.onPermissionResult(granted = true, canAskAgain = false)
        advanceUntilIdle()
        assertEquals(listOf(FakeAnkiDroid.DEFAULT, FakeAnkiDroid.ENGLISH), viewModel.uiState.value.decks)
        assertEquals(emptyList<Pair<SavedItem.Word, Long>>(), repository.sentWords)

        viewModel.onDeckPicked(FakeAnkiDroid.DEFAULT)
        advanceUntilIdle()

        assertEquals(listOf(word to FakeAnkiDroid.DEFAULT.id), repository.sentWords)
        assertEquals(AnkiSend.Sent, viewModel.uiState.value.send)
        assertEquals(FakeAnkiDroid.DEFAULT, preferences.deck)
        // The send does not turn the switch of the review screen on.
        assertFalse(preferences.saveToAnki)
    }

    @Test
    fun `a refused permission sends nothing`() = runTest {
        anki.state = AnkiAvailability.PermissionNeeded
        val viewModel = viewModel()
        viewModel.onWordLoaded(word)
        viewModel.onSendClick()

        viewModel.onPermissionResult(granted = false, canAskAgain = true)
        advanceUntilIdle()

        assertEquals(AnkiRefusal.Refused, viewModel.uiState.value.refusal)
        assertEquals(emptyList<Pair<SavedItem.Word, Long>>(), repository.sentWords)
    }

    @Test
    fun `closing the deck list sends nothing`() = runTest {
        anki.state = AnkiAvailability.Ready
        val viewModel = viewModel()
        viewModel.onWordLoaded(word)
        viewModel.onSendClick()
        advanceUntilIdle()

        viewModel.onDeckSheetDismiss()
        advanceUntilIdle()

        assertEquals(emptyList<Pair<SavedItem.Word, Long>>(), repository.sentWords)
        assertEquals(AnkiSend.Idle, viewModel.uiState.value.send)
    }

    @Test
    fun `a failure shows the reason and the button again`() = runTest {
        ready()
        repository.sendResult = AppResult.Failure(DomainError.AnkiWriteFailed)
        val viewModel = viewModel()
        viewModel.onWordLoaded(word)

        viewModel.onSendClick()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(AnkiSend.Idle, state.send)
        assertEquals(DomainError.AnkiWriteFailed, state.error)

        // The same tap again works once the cause is gone, and the old reason leaves the screen.
        repository.sendResult = null
        viewModel.onSendClick()
        advanceUntilIdle()

        assertEquals(AnkiSend.Sent, viewModel.uiState.value.send)
        assertNull(viewModel.uiState.value.error)
    }

    /** Another saved word has this note already. The backend's sentence is what the screen shows. */
    @Test
    fun `a note another word has shows the backend's own message`() = runTest {
        ready()
        val taken = DomainError.Api(
            status = 409,
            code = "ANKI_NOTE_ALREADY_LINKED",
            message = "Anki already has this word from another saved word.",
        )
        repository.sendResult = AppResult.Failure(taken)
        val viewModel = viewModel()
        viewModel.onWordLoaded(word)

        viewModel.onSendClick()
        advanceUntilIdle()

        assertEquals(taken, viewModel.uiState.value.error)
        assertEquals(AnkiSend.Idle, viewModel.uiState.value.send)
    }

    /** The deck was deleted in Anki. It must not be offered again, and the send goes on. */
    @Test
    fun `a missing deck clears the choice and opens the deck list`() = runTest {
        ready()
        repository.sendResult = AppResult.Failure(DomainError.AnkiDeckMissing)
        val viewModel = viewModel()
        viewModel.onWordLoaded(word)

        viewModel.onSendClick()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(DomainError.AnkiDeckMissing, state.error)
        assertNull(state.deck)
        assertNull(preferences.deck)
        assertEquals(listOf(FakeAnkiDroid.DEFAULT, FakeAnkiDroid.ENGLISH), state.decks)

        repository.sendResult = null
        viewModel.onDeckPicked(FakeAnkiDroid.DEFAULT)
        advanceUntilIdle()

        assertEquals(word to FakeAnkiDroid.DEFAULT.id, repository.sentWords.last())
        assertEquals(AnkiSend.Sent, viewModel.uiState.value.send)
    }

    @Test
    fun `a second tap while sending does nothing`() = runTest {
        ready()
        repository.sendGate = CompletableDeferred()
        val viewModel = viewModel()
        viewModel.onWordLoaded(word)

        viewModel.onSendClick()
        advanceUntilIdle()
        assertEquals(AnkiSend.Sending, viewModel.uiState.value.send)

        viewModel.onSendClick()
        advanceUntilIdle()
        repository.sendGate?.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, repository.sentWords.size)
        assertEquals(AnkiSend.Sent, viewModel.uiState.value.send)
    }

    /** The permission went away between the screen opening and the tap. */
    @Test
    fun `a send that finds AnkiDroid gone shows the new state`() = runTest {
        ready()
        val viewModel = viewModel()
        viewModel.onWordLoaded(word)
        repository.sendResult = AppResult.Failure(DomainError.AnkiUnavailable)

        viewModel.onSendClick()
        anki.state = AnkiAvailability.NotInstalled
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(AnkiAvailability.NotInstalled, state.availability)
        assertEquals(DomainError.AnkiUnavailable, state.error)
    }
}
