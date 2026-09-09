import type {
  CalendarDraft,
  CalendarItem,
  CalendarItemEnvelope,
} from "@/types/calendar";
import type {
  VocabularyCard,
  VocabularyDraft,
  VocabularyItem,
  VocabularyItemEnvelope,
} from "@/types/vocabulary";

export type AnalysisKind = "calendar" | "vocabulary";

export type PendingScreenshot = {
  uri: string;
  name: string;
  mimeType: "image/png" | "image/jpeg" | "image/webp";
  idempotencyKey: string;
};

type DraftEnvelope<Kind extends AnalysisKind, Draft> = {
  outcome: "draft";
  kind: Kind;
  reused: boolean;
  analysisId: string;
  expiresAt: string;
  draft: Draft;
};

export type CalendarDraftAnalysis = DraftEnvelope<"calendar", CalendarDraft>;
export type VocabularyDraftAnalysis = DraftEnvelope<
  "vocabulary",
  VocabularyDraft
>;
export type DraftAnalysis = CalendarDraftAnalysis | VocabularyDraftAnalysis;

export type SavedItemEnvelope = CalendarItemEnvelope | VocabularyItemEnvelope;
export type SavedItem =
  | { kind: "calendar"; item: CalendarItem }
  | { kind: "vocabulary"; item: VocabularyItem };

export type AnalyzeResponse = DraftAnalysis | SavedItemEnvelope;

/**
 * `selectedTerm` points at the candidate the user tapped and never changes;
 * `card` is the freely edited copy, so renaming the term keeps the pointer.
 */
export type VocabularySelection = {
  selectedTerm: string;
  card: VocabularyCard;
};

export type PendingFinalization = {
  analysisId: string;
  androidCalendarId: string;
  androidEventId: string;
};

export type PersistedFlow = {
  pendingScreenshot: PendingScreenshot | null;
  analysis: DraftAnalysis | null;
  vocabularySelection: VocabularySelection | null;
  pendingFinalization: PendingFinalization | null;
};
