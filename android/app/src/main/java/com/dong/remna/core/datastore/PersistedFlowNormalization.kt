package com.dong.remna.core.datastore

import com.dong.remna.core.domain.analysis.AnalysisKind
import com.dong.remna.core.domain.analysis.DraftAnalysis
import com.dong.remna.core.domain.analysis.PendingFinalization
import com.dong.remna.core.domain.analysis.PendingScreenshot
import com.dong.remna.core.domain.analysis.PersistedFlow
import com.dong.remna.core.domain.analysis.SampleKind
import com.dong.remna.core.domain.analysis.VocabularySelection
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** A flow holding nothing. What a first launch, an unusable file, or a reset produces. */
val emptyFlow = PersistedFlow()

/**
 * The `Json` the flow is written with and read back through.
 *
 * `classDiscriminator = "kind"` is what makes [DraftAnalysis] round-trip as
 * `{"kind": "calendar", …}`, matching the shape the Expo app stored and the backend sends.
 * `ignoreUnknownKeys` is what lets the stored `outcome: "draft"` — which the Expo app wrote and
 * this model no longer carries — be read without failing.
 */
internal val FlowJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    classDiscriminator = "kind"
}

/**
 * Rebuilds the flow from whatever is in storage. Port of `normalizePersistedFlow` in
 * `expo/src/lib/persisted-flow.ts`.
 *
 * A stored value can predate the vocabulary action or have been hand-edited, so each slot is
 * checked rather than merged blindly. Cross-field rules are part of that: a vocabulary flow can
 * never carry a pending Android event, and a calendar flow can never carry a word selection.
 * Dropping a stale draft is safe — the server-side draft expires and is purged within 24 hours.
 *
 * `flow-storage.ts`'s v1→v2 legacy migration is deliberately **not** ported: a fresh install of the
 * native app has no legacy data to migrate (PLAN.md → "Pure logic to port").
 */
fun normalizePersistedFlow(raw: JsonElement?): PersistedFlow {
    val stored = raw as? JsonObject ?: return emptyFlow

    val analysis = stored.read("analysis", DraftAnalysis.serializer())
    val pendingScreenshot = stored.read("pendingScreenshot", PendingScreenshot.serializer())
    val pendingFinalization = if (analysis?.kind == AnalysisKind.Calendar) {
        stored.read("pendingFinalization", PendingFinalization.serializer())
    } else {
        null
    }
    return PersistedFlow(
        pendingScreenshot = pendingScreenshot,
        analysis = analysis,
        // A calendar flow can never carry a word selection.
        vocabularySelection = if (analysis?.kind == AnalysisKind.Vocabulary) {
            stored.read("vocabularySelection", VocabularySelection.serializer())
        } else {
            null
        },
        // A vocabulary flow creates no Android event, so it can never carry a pending finalization.
        pendingFinalization = pendingFinalization,
        // A switch needs a draft to switch, a kind that differs from the one it is on, and no
        // Android event behind it.
        pendingKindSwitch = stored.read("pendingKindSwitch", AnalysisKind.serializer())
            ?.takeIf { kind -> analysis != null && kind != analysis.kind && pendingFinalization == null },
        draftEdited = analysis != null && stored.read("draftEdited", Boolean.serializer()) == true,
        // The sample describes a screenshot. With no screenshot there is nothing to describe. A
        // name this version does not know is dropped, like every other slot that does not decode.
        sample = if (pendingScreenshot != null) stored.read("sample", SampleKind.serializer()) else null,
    )
}

/** Convenience over the stored string. Unparseable text is the empty flow, never a crash. */
fun normalizePersistedFlow(raw: String?): PersistedFlow {
    if (raw.isNullOrBlank()) return emptyFlow
    val element = runCatching { FlowJson.parseToJsonElement(raw) }.getOrNull()
    return normalizePersistedFlow(element)
}

/**
 * One slot, decoded or dropped.
 *
 * Every rejection the Expo version spells out by hand — a missing field, a value of the wrong type,
 * a mime type outside the three allowed, an analysis with no `kind` — is a decode failure here,
 * because the domain model declares those fields required. Failure is swallowed on purpose: a
 * corrupt slot must cost the user that slot, not the whole flow.
 */
private fun <T> JsonObject.read(key: String, deserializer: DeserializationStrategy<T>): T? =
    runCatching { FlowJson.decodeFromJsonElement(deserializer, this[key] ?: return null) }.getOrNull()
