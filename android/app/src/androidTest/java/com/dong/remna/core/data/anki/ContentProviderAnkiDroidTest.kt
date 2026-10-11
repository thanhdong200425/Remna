@file:OptIn(ExperimentalTime::class)

package com.dong.remna.core.data.anki

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.domain.anki.AnkiAvailability
import com.dong.remna.core.domain.anki.AnkiDeck
import com.dong.remna.core.domain.anki.AnkiPreferences
import com.dong.remna.core.domain.library.SavedItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * [ContentProviderAnkiDroid] against the real AnkiDroid.
 *
 * The provider names in that class come from reading AnkiDroid's source, and only a run against the
 * app can show that they are right. So the second half of this class needs AnkiDroid installed, opened
 * once, and the permission given. Like `CalendarContractCalendarsTest`, it skips itself without them.
 * Give the permission once per device with:
 *
 * ```
 * adb shell pm grant com.dong.remnas.debug com.ichi2.anki.permission.READ_WRITE_DATABASE
 * ```
 *
 * Every note this test adds has the word `remnas-test-<random>`, and the test deletes it at the end.
 */
@RunWith(AndroidJUnit4::class)
class ContentProviderAnkiDroidTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = InMemoryPreferences()
    private val anki = ContentProviderAnkiDroid(context, preferences, Dispatchers.IO)

    private val addedNoteIds = mutableListOf<String>()

    @After
    fun tearDown() {
        addedNoteIds.forEach { id ->
            // Not every AnkiDroid version lets another app delete a note. A note that stays has the
            // tag "remnas" and a word that starts with "remnas-test-", so it is easy to find.
            runCatching { context.contentResolver.delete(Uri.parse("$NOTES/$id"), null, null) }
        }
    }

    // --- with no AnkiDroid ------------------------------------------------------------------------

    /** The state every user starts in. Nothing may throw, and nothing may reach the provider. */
    @Test
    fun withoutAnkiDroidItIsNotInstalledAndNothingThrows() = runBlocking {
        assumeTrue("AnkiDroid is installed", anki.availability() == AnkiAvailability.NotInstalled)

        val unavailable = AppResult.Failure(DomainError.AnkiUnavailable)
        assertEquals(unavailable, anki.decks())
        assertEquals(unavailable, anki.addWord(deckId = 1, word = word()))
        assertEquals(unavailable, anki.hasNote("1"))
    }

    // --- with AnkiDroid ---------------------------------------------------------------------------

    /**
     * Remnas talks only to the real AnkiDroid: the provider and the permission must both belong to
     * its package. This shows that the rule accepts the real app. It needs no permission and writes
     * nothing, so it runs on every device that has AnkiDroid with its API on.
     */
    @Test
    fun theInstalledAnkiDroidIsTrusted() {
        val provider = context.packageManager.resolveContentProvider("com.ichi2.anki.flashcards", 0)
        assumeTrue("AnkiDroid is not installed, or its API is off", provider != null)

        assertTrue(
            "The real AnkiDroid must not count as missing",
            anki.availability() in setOf(AnkiAvailability.PermissionNeeded, AnkiAvailability.Ready),
        )
    }

    @Test
    fun theDeckListHasTheDefaultDeck() = runBlocking {
        assumeReady()

        val decks = (anki.decks() as AppResult.Success).data

        assertTrue("AnkiDroid always has at least one deck", decks.isNotEmpty())
        assertEquals(decks.sortedBy { it.name.lowercase() }, decks)
    }

    /** The main rule of the whole feature: a second send of the same word adds nothing. */
    @Test
    fun aWordIsAddedOnceAndFoundAgain() = runBlocking {
        assumeReady()
        val deck = firstDeck()
        val word = word()

        val first = (anki.addWord(deck.id, word) as AppResult.Success).data
        addedNoteIds += first
        val second = (anki.addWord(deck.id, word) as AppResult.Success).data

        assertEquals(first, second)
        assertEquals(AppResult.Success(true), anki.hasNote(first))
        assertNotNull("the note type id is remembered", preferences.noteTypeId)
    }

    /** A word with HTML characters must come back as the same note, not as a second one. */
    @Test
    fun aWordWithHtmlCharactersIsFoundAgain() = runBlocking {
        assumeReady()
        val deck = firstDeck()
        val word = word(term = "remnas-test-${UUID.randomUUID()} R&D <b>", definition = "a < b\nsecond line")

        val first = (anki.addWord(deck.id, word) as AppResult.Success).data
        addedNoteIds += first

        assertEquals(first, (anki.addWord(deck.id, word) as AppResult.Success).data)
    }

    /**
     * Brackets and braces go to Anki as entities. Anki makes its checksum from the field as plain
     * text, so this shows that Remnas still finds the note of such a word.
     */
    @Test
    fun aWordWithAnkiMarkupIsFoundAgain() = runBlocking {
        assumeReady()
        val deck = firstDeck()
        val word =
            word(term = "remnas-test-${UUID.randomUUID()} [sound:x.mp3] {{c1::a}}", definition = "[latex]x[/latex]")

        val first = (anki.addWord(deck.id, word) as AppResult.Success).data
        addedNoteIds += first

        assertEquals(first, (anki.addWord(deck.id, word) as AppResult.Success).data)
    }

    /**
     * A backslash goes to Anki in its full-width form, so no MathJax can start. The search for the
     * note must use that form too, or a second send would add a second note.
     */
    @Test
    fun aWordWithABackslashIsFoundAgain() = runBlocking {
        assumeReady()
        val deck = firstDeck()
        val word = word(term = "remnas-test-${UUID.randomUUID()} C:\\Users \\(x\\)", definition = "\\[y\\]")

        val first = (anki.addWord(deck.id, word) as AppResult.Success).data
        addedNoteIds += first

        assertEquals(first, (anki.addWord(deck.id, word) as AppResult.Success).data)
    }

    /** Anki was installed again, or the user cleared Remnas: the note type is found by its name. */
    @Test
    fun theNoteTypeIsFoundAgainWithoutTheRememberedId() = runBlocking {
        assumeReady()
        val deck = firstDeck()
        val first = (anki.addWord(deck.id, word()) as AppResult.Success).data
        addedNoteIds += first
        val created = preferences.noteTypeId

        preferences.noteTypeId = null
        val second = (anki.addWord(deck.id, word()) as AppResult.Success).data
        addedNoteIds += second

        assertEquals(created, preferences.noteTypeId)
    }

    @Test
    fun aNoteThatDoesNotExistIsNotThere() = runBlocking {
        assumeReady()

        assertEquals(AppResult.Success(false), anki.hasNote("1"))
    }

    @Test
    fun aDeckThatDoesNotExistIsMissing() = runBlocking {
        assumeReady()

        assertEquals(AppResult.Failure(DomainError.AnkiDeckMissing), anki.addWord(deckId = 42, word = word()))
    }

    private fun assumeReady() = assumeTrue(
        "Install AnkiDroid, open it once, and grant READ_WRITE_DATABASE first",
        anki.availability() == AnkiAvailability.Ready,
    )

    private suspend fun firstDeck(): AnkiDeck = (anki.decks() as AppResult.Success).data.first()

    private fun word(
        term: String = "remnas-test-${UUID.randomUUID()}",
        definition: String = "A word made by a test of Remnas.",
    ) = SavedItem.Word(
        id = "item-1",
        term = term,
        definition = definition,
        partOfSpeech = "noun",
        pronunciation = null,
        example = "This is a remnas-test.",
        sourceSentence = null,
        createdAt = Instant.parse("2026-10-11T00:00:00Z"),
    )

    private class InMemoryPreferences : AnkiPreferences {
        var noteTypeId: Long? = null

        override suspend fun deck(): AnkiDeck? = null

        override suspend fun setDeck(deck: AnkiDeck?): AppResult<Unit> = AppResult.Success(Unit)

        override suspend fun saveToAnki(): Boolean = false

        override suspend fun setSaveToAnki(on: Boolean): AppResult<Unit> = AppResult.Success(Unit)

        override suspend fun noteTypeId(): Long? = noteTypeId

        override suspend fun setNoteTypeId(id: Long): AppResult<Unit> {
            noteTypeId = id
            return AppResult.Success(Unit)
        }
    }

    private companion object {
        const val NOTES = "content://com.ichi2.anki.flashcards/notes"
    }
}
