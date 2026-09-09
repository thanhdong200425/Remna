package com.dong.remna.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.dong.remna.core.common.AppResult
import com.dong.remna.core.datastore.di.AnalysisFlowStore
import com.dong.remna.core.domain.analysis.PersistedFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The in-flight analysis flow, on disk. Replaces `expo/src/lib/flow-storage.ts`, which kept it in
 * `localStorage` over SQLite.
 *
 * This has to survive process death. [PersistedFlow.pendingFinalization] names an Android calendar
 * event Remna already created but has not finalized server-side, and losing it orphans that event
 * in the user's calendar forever.
 *
 * That is why [write] is a suspending call that *completes* the write rather than launching it:
 * `DataStore.edit` returns only once the new value is durable, so a caller that awaits it knows the
 * event is recorded before it goes on to finalize. The Expo code calls `writeFlow` synchronously at
 * the same point, for exactly this reason (PLAN.md → "The analysis flow state machine", step 4).
 *
 * The whole flow is one JSON string rather than a key per field, so a crash can never leave two
 * halves of a flow disagreeing: DataStore replaces the file atomically.
 */
@Singleton
class AnalysisFlowDataStore
@Inject
constructor(
    @param:AnalysisFlowStore private val dataStore: DataStore<Preferences>,
) {

    /** The flow as it stands, re-emitted on every write. Normalized on the way out, always. */
    val flow: Flow<PersistedFlow> = dataStore.data.map { preferences ->
        normalizePersistedFlow(preferences[FLOW])
    }

    /** A single read, for the launch-time restore that decides which screen to resume onto. */
    suspend fun read(): PersistedFlow = flow.first()

    /**
     * Replaces the stored flow and returns only once the write is durable.
     *
     * Normalizing on the way *in* as well as out is deliberate: it makes the invariants
     * ("a vocabulary flow carries no pending finalization") true of the file itself, not merely of
     * what callers happen to see, so a file inspected on device says what the app believes.
     */
    suspend fun write(flow: PersistedFlow): AppResult<Unit> = dataStoreResultOf {
        val normalized = normalizePersistedFlow(FlowJson.encodeToJsonElement(PersistedFlow.serializer(), flow))
        dataStore.edit { preferences ->
            preferences[FLOW] = FlowJson.encodeToString(PersistedFlow.serializer(), normalized)
        }
    }

    /** Back to [emptyFlow]. What finalize, reject and replace-the-screenshot all end with. */
    suspend fun clear(): AppResult<Unit> = dataStoreResultOf {
        dataStore.edit { preferences -> preferences.remove(FLOW) }
    }

    private companion object {
        val FLOW = stringPreferencesKey("analysis_flow")
    }
}
