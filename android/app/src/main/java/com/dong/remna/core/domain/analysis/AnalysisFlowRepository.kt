package com.dong.remna.core.domain.analysis

import com.dong.remna.core.common.AppResult
import kotlinx.coroutines.flow.Flow

/**
 * An image Remna has been handed but has not copied yet: a Share Sheet payload or a Photo Picker
 * result.
 *
 * [uri] is a `content://` string the app holds only a temporary grant on, which is exactly why it
 * cannot be stored — [AnalysisFlowRepository.setPendingScreenshot] copies the bytes into Remna's
 * own cache first. [declaredMimeType] is what the sender claimed, and may be null or wrong; the
 * data layer resolves the real type before trusting it.
 */
data class ScreenshotSource(val uri: String, val declaredMimeType: String? = null)

/**
 * The in-flight analysis flow: one screenshot on its way to becoming an event or a word.
 *
 * Replaces `AnalysisFlowProvider` in `expo/src/components/analysis-flow-provider.tsx`. It is a
 * `@Singleton` rather than a composition local because Home (its Resume affordance), intake and the
 * draft screen all read the same flow, and a composition local cannot outlive the composition
 * (PLAN.md → "Package layout").
 *
 * **Incomplete on purpose.** M1 needs the three methods below. `confirmCalendar` and
 * `confirmVocabulary` arrive with M2 and M4, alongside the platform code they depend on.
 */
interface AnalysisFlowRepository {

    /** The stored flow, re-emitted on every write. Empty on a first launch. */
    val flow: Flow<PersistedFlow>

    /**
     * Stages [source] into app cache and makes it the flow's screenshot, discarding whatever the
     * flow held.
     *
     * The cleanup sequence is `setPendingScreenshot`'s in the Expo provider, and its order is not
     * negotiable: the previous draft is cancelled server-side and the previous cached file is
     * deleted before the new flow is written. **Asking the user first is the caller's job** — this
     * method discards without prompting, because a repository cannot show a dialog.
     *
     * Fails without touching the stored flow when the file is not PNG/JPEG/WebP or cannot be
     * copied, so a bad pick never costs the user the draft they already had.
     */
    suspend fun setPendingScreenshot(source: ScreenshotSource): AppResult<Unit>

    /**
     * Uploads the staged screenshot and stores what came back.
     *
     * A draft is written into the flow. An existing item clears the flow and deletes the cached
     * file, because that screenshot is already saved and there is nothing left to review.
     */
    suspend fun analyze(): AppResult<AnalyzeOutcome>

    /**
     * Throws the flow away: cancel the draft server-side, delete the cached file, reset.
     *
     * Deleting the pending Android calendar event is the first step of this sequence and lands with
     * M2, when there is a `CalendarContract` integration to delete it with. Nothing in M1 can
     * create one.
     */
    suspend fun reject(): AppResult<Unit>
}
