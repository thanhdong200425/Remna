package com.dong.remna.core.data.anki

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import android.database.Cursor
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.pm.PermissionInfoCompat
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.common.Dispatcher
import com.dong.remna.core.common.DomainError
import com.dong.remna.core.common.RemnaDispatcher
import com.dong.remna.core.common.map
import com.dong.remna.core.domain.anki.ANKI_PERMISSION
import com.dong.remna.core.domain.anki.AnkiAvailability
import com.dong.remna.core.domain.anki.AnkiDeck
import com.dong.remna.core.domain.anki.AnkiDroid
import com.dong.remna.core.domain.anki.AnkiPreferences
import com.dong.remna.core.domain.library.SavedItem
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [AnkiDroid] over the AnkiDroid content provider.
 *
 * The provider is called directly, with no library, for the same reason the calendar code calls
 * `CalendarContract` directly: the calls are few, and the note id they return is what the backend
 * stores. The official wrapper library would add a second repository host and a GPL question for
 * seven small calls. This file is the only place that knows the provider's names, so a change of
 * that choice changes only this file.
 *
 * The names below are the public contract of AnkiDroid (`FlashCardsContract` in its `api` module).
 *
 * Every provider call runs on the IO dispatcher, and every one can throw: AnkiDroid checks the
 * permission on each call, and it answers null when it has no collection yet. So each public method
 * turns every exception into a [DomainError].
 */
@Singleton
class ContentProviderAnkiDroid
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
    private val preferences: AnkiPreferences,
    @param:Dispatcher(RemnaDispatcher.IO) private val ioDispatcher: CoroutineDispatcher,
) : AnkiDroid {

    private val resolver: ContentResolver get() = context.contentResolver

    override fun availability(): AnkiAvailability {
        val packages = context.packageManager
        // AnkiDroid's own setting "Enable AnkiDroid API" switches the provider off. Android then
        // answers null here, exactly as it does with no AnkiDroid at all.
        val provider = packages.resolveContentProvider(AUTHORITY, 0)
            ?: return if (packages.isInstalled(ANKI_DROID_PACKAGE)) {
                AnkiAvailability.ApiOff
            } else {
                AnkiAvailability.NotInstalled
            }
        // Another app that took the authority is not AnkiDroid. Every provider call below goes
        // through this method first, so nothing is ever sent to it. See [isAnkiDroid].
        val permission = packages.ankiPermission()
        val trusted = isAnkiDroid(
            providerPackage = provider.packageName,
            permissionOwner = permission?.packageName,
            permissionAsksTheUser = permission != null &&
                PermissionInfoCompat.getProtection(permission) == PermissionInfo.PROTECTION_DANGEROUS,
            signedByAKnownKey = packages.ankiDroidIsSignedByAKnownKey(),
        )
        if (!trusted) return AnkiAvailability.NotInstalled

        val granted = ContextCompat.checkSelfPermission(context, ANKI_PERMISSION) == PackageManager.PERMISSION_GRANTED
        return if (granted) AnkiAvailability.Ready else AnkiAvailability.PermissionNeeded
    }

    override suspend fun decks(): AppResult<List<AnkiDeck>> = provider { queryDecks() }

    override suspend fun addWord(deckId: Long, word: SavedItem.Word): AppResult<String> {
        val remembered = preferences.noteTypeId()
        val added = provider {
            if (queryDecks().none { it.id == deckId }) throw DeckMissing()

            val noteType = pickNoteType(remembered, queryNoteTypes()) ?: createNoteType()
            val values = ankiFieldValues(word, noteType.fields)
            val noteId = findNote(noteType.id, word.term, firstField = values.first())
                ?: insertNote(noteType.id, deckId, values)
            Added(noteId = noteId, noteTypeId = noteType.id)
        }
        if (added is AppResult.Success && added.data.noteTypeId != remembered) {
            // A failed write only costs one lookup by name next time, so its result is not checked.
            preferences.setNoteTypeId(added.data.noteTypeId)
        }
        return added.map { it.noteId.toString() }
    }

    override suspend fun hasNote(noteId: String): AppResult<Boolean> = provider {
        val id = noteId.toLongOrNull() ?: return@provider false
        // AnkiDroid answers an empty cursor for a note that is gone, and null when it cannot read.
        query(notesUri(id), arrayOf(NOTE_ID)) { cursor -> cursor.count > 0 }
    }

    // --- provider calls ---------------------------------------------------------------------

    private fun queryDecks(): List<AnkiDeck> = query(uri("decks"), projection = null) { cursor ->
        val id = cursor.getColumnIndexOrThrow(DECK_ID)
        val name = cursor.getColumnIndexOrThrow(DECK_NAME)
        val filtered = cursor.getColumnIndex(DECK_FILTERED)
        buildList {
            while (cursor.moveToNext()) {
                // AnkiDroid refuses a new card in a filtered deck, so the user never gets to pick one.
                // The column holds a Boolean in new versions and a number in old ones, so it is read
                // as text.
                val isFiltered = filtered >= 0 && cursor.getString(filtered) in FILTERED_VALUES
                if (!isFiltered) add(AnkiDeck(id = cursor.getLong(id), name = cursor.getString(name)))
            }
        }
    }.sortedBy { it.name.lowercase() }

    private fun queryNoteTypes(): List<NoteTypeInfo> = query(uri("models"), projection = null) { cursor ->
        val id = cursor.getColumnIndexOrThrow(NOTE_TYPE_ID)
        val name = cursor.getColumnIndexOrThrow(NOTE_TYPE_NAME_COLUMN)
        val fields = cursor.getColumnIndexOrThrow(NOTE_TYPE_FIELD_NAMES)
        buildList {
            while (cursor.moveToNext()) {
                add(
                    NoteTypeInfo(
                        id = cursor.getLong(id),
                        name = cursor.getString(name),
                        fields = cursor.getString(fields).split(FIELD_SEPARATOR),
                    ),
                )
            }
        }
    }

    /** Two calls, because the provider creates a note type with empty card templates. */
    private fun createNoteType(): NoteTypeInfo {
        val noteType = ContentValues().apply {
            put(NOTE_TYPE_NAME_COLUMN, NOTE_TYPE_NAME)
            put(NOTE_TYPE_FIELD_NAMES, NOTE_TYPE_FIELDS.joinToString(FIELD_SEPARATOR.toString()))
            put(NOTE_TYPE_CARD_COUNT, 1)
            put(NOTE_TYPE_CSS, CARD_CSS)
            put(NOTE_TYPE_SORT_FIELD, 0)
        }
        val id = resolver.insert(uri("models"), noteType)?.lastPathSegment?.toLongOrNull() ?: throw NoAnswer()

        val card = ContentValues().apply {
            put(TEMPLATE_NAME, CARD_NAME)
            put(TEMPLATE_FRONT, FRONT)
            put(TEMPLATE_BACK, BACK)
        }
        resolver.update(uri("models/$id/templates/0"), card, null, null)
        return NoteTypeInfo(id = id, name = NOTE_TYPE_NAME, fields = NOTE_TYPE_FIELDS)
    }

    /**
     * The note of this note type whose first field is [firstField], or null.
     *
     * `notes_v2` takes the selection as SQL on Anki's notes table. All values are numbers that this
     * code produced, so they are written into the text: older AnkiDroid versions ignore selection
     * arguments on this route. The checksum can match another word, so the field itself is compared.
     *
     * Two checksums are asked for. Anki makes it from the field as plain text. For a word with a
     * character that is stored as an entity, such as a bracket, an Anki version can use the text
     * with the entity or the text the card shows. The exact compare below is what decides.
     */
    private fun findNote(noteTypeId: Long, plainWord: String, firstField: String): Long? {
        val checksums = setOf(ankiChecksum(ankiText(plainWord)), ankiChecksum(firstField)).joinToString(", ")
        val selection = "$NOTE_TYPE_OF_NOTE = $noteTypeId and $NOTE_CHECKSUM in ($checksums)"
        return query(uri("notes_v2"), arrayOf(NOTE_ID, NOTE_FIELDS), selection) { cursor ->
            val id = cursor.getColumnIndexOrThrow(NOTE_ID)
            val fields = cursor.getColumnIndexOrThrow(NOTE_FIELDS)
            var found: Long? = null
            while (found == null && cursor.moveToNext()) {
                if (cursor.getString(fields).substringBefore(FIELD_SEPARATOR) == firstField) found = cursor.getLong(id)
            }
            found
        }
    }

    /**
     * A plain insert puts the new card into the default deck of the note type. So the cards of the
     * note are moved to the chosen deck right after, as AnkiDroid's own API library does.
     */
    private fun insertNote(noteTypeId: Long, deckId: Long, values: List<String>): Long {
        val note = ContentValues().apply {
            put(NOTE_TYPE_OF_NOTE, noteTypeId)
            put(NOTE_FIELDS, values.joinToString(FIELD_SEPARATOR.toString()))
            put(NOTE_TAGS, NOTE_TAG)
        }
        val id = resolver.insert(uri("notes"), note)?.lastPathSegment?.toLongOrNull() ?: throw NoAnswer()

        val cards = query(uri("notes/$id/cards"), projection = null) { cursor ->
            val ordinal = cursor.getColumnIndexOrThrow(CARD_ORDINAL)
            buildList { while (cursor.moveToNext()) add(cursor.getString(ordinal)) }
        }
        val deck = ContentValues().apply { put(CARD_DECK_ID, deckId) }
        cards.forEach { ordinal -> resolver.update(uri("notes/$id/cards/$ordinal"), deck, null, null) }
        return id
    }

    private fun notesUri(noteId: Long): Uri = uri("notes/$noteId")

    private fun uri(path: String): Uri = Uri.parse("content://$AUTHORITY/$path")

    /** A null cursor means AnkiDroid could not read its collection. It is never "no rows". */
    private fun <T> query(uri: Uri, projection: Array<String>?, selection: String? = null, read: (Cursor) -> T): T =
        (resolver.query(uri, projection, selection, null, null) ?: throw NoAnswer()).use(read)

    /**
     * Runs provider calls on the IO dispatcher and turns every failure into a [DomainError].
     *
     * The state is read first, so a call with no AnkiDroid or no permission never reaches the
     * provider. A `SecurityException` can still come: Android can take the permission away between
     * the read and the call.
     */
    private suspend fun <T> provider(calls: () -> T): AppResult<T> {
        if (availability() != AnkiAvailability.Ready) return AppResult.Failure(DomainError.AnkiUnavailable)
        return withContext(ioDispatcher) {
            try {
                AppResult.Success(calls())
            } catch (_: SecurityException) {
                AppResult.Failure(DomainError.AnkiUnavailable)
            } catch (_: DeckMissing) {
                AppResult.Failure(DomainError.AnkiDeckMissing)
            } catch (_: Exception) {
                // No suspend call is inside `calls`, so this cannot hide a cancellation.
                AppResult.Failure(DomainError.AnkiWriteFailed)
            }
        }
    }

    /**
     * Android 9 and later answer this themselves, and the answer is also right after AnkiDroid
     * changes its key: Android keeps the proof that the old key allowed the new one.
     *
     * Android 8 can only list the signers. Every one of them must be known, because some old Android
     * versions list a certificate that did not sign the whole package next to the real one.
     */
    private fun PackageManager.ankiDroidIsSignedByAKnownKey(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ANKI_DROID_SIGNERS.any { digest ->
                hasSigningCertificate(ANKI_DROID_PACKAGE, digest.hexToBytes(), PackageManager.CERT_INPUT_SHA256)
            }
        } else {
            val signers = try {
                @Suppress("DEPRECATION", "PackageManagerGetSignatures")
                getPackageInfo(ANKI_DROID_PACKAGE, PackageManager.GET_SIGNATURES).signatures
            } catch (_: PackageManager.NameNotFoundException) {
                null
            }
            areKnownAnkiDroidSigners(signers.orEmpty().map { sha256Hex(it.toByteArray()) })
        }

    private fun PackageManager.ankiPermission(): PermissionInfo? = try {
        getPermissionInfo(ANKI_PERMISSION, 0)
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    private fun PackageManager.isInstalled(packageName: String): Boolean = try {
        getPackageInfo(packageName, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    private data class Added(val noteId: Long, val noteTypeId: Long)

    private class DeckMissing : Exception()

    private class NoAnswer : Exception()

    private companion object {
        const val AUTHORITY = "com.ichi2.anki.flashcards"

        const val DECK_ID = "deck_id"
        const val DECK_NAME = "deck_name"
        const val DECK_FILTERED = "deck_dyn"
        val FILTERED_VALUES = setOf("true", "1")

        const val NOTE_TYPE_ID = "_id"
        const val NOTE_TYPE_NAME_COLUMN = "name"
        const val NOTE_TYPE_FIELD_NAMES = "field_names"
        const val NOTE_TYPE_CARD_COUNT = "num_cards"
        const val NOTE_TYPE_CSS = "css"
        const val NOTE_TYPE_SORT_FIELD = "sort_field_index"

        const val TEMPLATE_NAME = "card_template_name"
        const val TEMPLATE_FRONT = "question_format"
        const val TEMPLATE_BACK = "answer_format"

        const val NOTE_ID = "_id"
        const val NOTE_TYPE_OF_NOTE = "mid"
        const val NOTE_FIELDS = "flds"
        const val NOTE_TAGS = "tags"
        const val NOTE_CHECKSUM = "csum"

        const val CARD_ORDINAL = "ord"
        const val CARD_DECK_ID = "deck_id"
    }
}
