import type {
  DraftAnalysis,
  PendingFinalization,
  PendingScreenshot,
  PersistedFlow,
  VocabularySelection,
} from "@/types/analysis";

export const emptyFlow: PersistedFlow = {
  pendingScreenshot: null,
  analysis: null,
  vocabularySelection: null,
  pendingFinalization: null,
};

const mimeTypes = ["image/png", "image/jpeg", "image/webp"];

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null;
}

function isString(value: unknown): value is string {
  return typeof value === "string";
}

function readScreenshot(value: unknown): PendingScreenshot | null {
  if (!isRecord(value)) return null;
  const { uri, name, mimeType, idempotencyKey } = value;
  if (
    !isString(uri) ||
    !isString(name) ||
    !isString(idempotencyKey) ||
    !isString(mimeType) ||
    !mimeTypes.includes(mimeType)
  ) {
    return null;
  }
  return value as unknown as PendingScreenshot;
}

function readAnalysis(value: unknown): DraftAnalysis | null {
  if (!isRecord(value)) return null;
  if (value.outcome !== "draft") return null;
  if (value.kind !== "calendar" && value.kind !== "vocabulary") return null;
  if (!isString(value.analysisId) || !isRecord(value.draft)) return null;
  return value as unknown as DraftAnalysis;
}

function readSelection(
  value: unknown,
  analysis: DraftAnalysis | null,
): VocabularySelection | null {
  if (analysis?.kind !== "vocabulary" || !isRecord(value)) return null;
  const card = value.card;
  if (!isString(value.selectedTerm) || !isRecord(card)) return null;
  if (!isString(card.term) || !isString(card.definition)) return null;
  return value as unknown as VocabularySelection;
}

function readFinalization(
  value: unknown,
  analysis: DraftAnalysis | null,
): PendingFinalization | null {
  if (analysis?.kind !== "calendar" || !isRecord(value)) return null;
  if (
    !isString(value.analysisId) ||
    !isString(value.androidCalendarId) ||
    !isString(value.androidEventId)
  ) {
    return null;
  }
  return value as unknown as PendingFinalization;
}

/**
 * Rebuilds the flow from whatever is in storage.
 *
 * A stored value can predate the vocabulary action or have been hand-edited, so
 * each slot is checked rather than merged blindly. Cross-field rules are part of
 * that: a vocabulary flow can never carry a pending Android event, and a
 * calendar flow can never carry a word selection. Dropping a stale draft is
 * safe — the server-side draft expires and is purged within 24 hours.
 */
export function normalizePersistedFlow(raw: unknown): PersistedFlow {
  if (!isRecord(raw)) return emptyFlow;

  const analysis = readAnalysis(raw.analysis);
  return {
    pendingScreenshot: readScreenshot(raw.pendingScreenshot),
    analysis,
    vocabularySelection: readSelection(raw.vocabularySelection, analysis),
    pendingFinalization: readFinalization(raw.pendingFinalization, analysis),
  };
}
