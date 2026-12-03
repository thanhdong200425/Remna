package com.dong.remna.core.domain.onboarding

import com.dong.remna.core.common.AppResult
import com.dong.remna.core.domain.feedback.FeedbackCategory
import com.dong.remna.core.domain.feedback.FeedbackRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * The answers to "Where did you hear about Remnas?" (vc11, 2026-12-03). The user chose the list.
 *
 * [value] goes to Analytics as the `channel` parameter. It is written by hand, so a rename of an
 * enum value does not change what GA4 already counted.
 */
enum class AcquisitionChannel(val value: String) {
    PlayStore("play_store"),
    TikTok("tiktok"),
    YouTube("youtube"),
    Instagram("instagram"),
    ProductHunt("product_hunt"),
    HackerNews("hacker_news"),
    Google("google"),
    AiChat("ai_chat"),
    Friend("friend"),
    Other("other"),
}

/** The longest text the user can type for "Other". */
const val MAX_ACQUISITION_NOTE_CHARS = 200

/** Starts the feedback message, so the team can tell these answers from bug reports. */
const val ACQUISITION_NOTE_PREFIX = "[acquisition] "

/**
 * The text typed for "Other", kept on the device until it is sent.
 *
 * The question shows before Sign in, and `POST /feedback` needs a session. So the text waits here,
 * and [SendPendingAcquisitionNote] sends it after the first sign-in. Analytics never gets this
 * text: only the `channel=other` value (`docs/firebase-analytics.md` allows no typed text).
 */
interface AcquisitionNoteStore {
    /** Null when nothing waits. */
    val pendingNote: Flow<String?>

    suspend fun save(note: String): AppResult<Unit>

    suspend fun clear(): AppResult<Unit>
}

/**
 * Sends the "Other" text through `POST /feedback`, then forgets it.
 *
 * Safe to call on every start: it sends only while a text waits, and it clears the text after the
 * server accepts it. A failure (no network, rate limit) keeps the text for the next start.
 */
class SendPendingAcquisitionNote
@Inject
constructor(
    private val store: AcquisitionNoteStore,
    private val feedback: FeedbackRepository,
) {
    suspend operator fun invoke() {
        val note = store.pendingNote.first()?.takeIf { it.isNotBlank() } ?: return
        if (feedback.send(ACQUISITION_NOTE_PREFIX + note, FeedbackCategory.Other) is AppResult.Success) {
            store.clear()
        }
    }
}

/** The text as it is stored: trimmed, cut to [MAX_ACQUISITION_NOTE_CHARS]. Null when nothing is left. */
fun cleanAcquisitionNote(text: String): String? = text.trim().take(MAX_ACQUISITION_NOTE_CHARS).trim().ifEmpty { null }
