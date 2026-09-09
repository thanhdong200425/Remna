export type VocabularyField =
  "term" | "definition" | "partOfSpeech" | "pronunciation" | "example";

/** The editable card. `term` and `definition` are required to save. */
export type VocabularyCard = {
  term: string;
  definition: string;
  partOfSpeech: string | null;
  pronunciation: string | null;
  example: string | null;
};

/**
 * A candidate word, already carrying a complete card. `surfaceForm` is the form
 * as it appears in `sourceSentence`, which is what makes inline highlighting
 * possible; `term` is its dictionary headword.
 */
export type VocabularyCandidate = VocabularyCard & {
  surfaceForm: string;
  origin: "detected" | "typed";
};

export type VocabularyDraft = {
  sourceSentence: string | null;
  candidates: VocabularyCandidate[];
  selectedTerm: string | null;
};

export type VocabularyItem = {
  id: string;
  term: string;
  definition: string;
  partOfSpeech: string | null;
  pronunciation: string | null;
  example: string | null;
  sourceSentence: string | null;
  createdAt: string;
  screenshot?: { url: string; accessToken: string };
};

export type VocabularyItemEnvelope = {
  outcome: "existing_item";
  kind: "vocabulary";
  reused: true;
  item: VocabularyItem;
};

export type VocabularySelectionResponse = {
  analysisId: string;
  kind: "vocabulary";
  draft: VocabularyDraft;
};
