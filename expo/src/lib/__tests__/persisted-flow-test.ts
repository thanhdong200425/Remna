import { emptyFlow, normalizePersistedFlow } from "@/lib/persisted-flow";

const screenshot = {
  uri: "file:///cache/remna-calendar/a.png",
  name: "a.png",
  mimeType: "image/png",
  idempotencyKey: "550e8400-e29b-41d4-a716-446655440000",
};

const calendarAnalysis = {
  outcome: "draft",
  kind: "calendar",
  reused: false,
  analysisId: "analysis-1",
  expiresAt: "2026-09-05T00:00:00.000Z",
  draft: { title: "Team planning", timeZone: "Asia/Ho_Chi_Minh" },
};

const vocabularyAnalysis = {
  ...calendarAnalysis,
  kind: "vocabulary",
  draft: { sourceSentence: null, candidates: [], selectedTerm: null },
};

const selection = {
  selectedTerm: "skepticism",
  card: {
    term: "skepticism",
    definition: "An attitude of doubting.",
    partOfSpeech: null,
    pronunciation: null,
    example: null,
  },
};

const finalization = {
  analysisId: "analysis-1",
  androidCalendarId: "cal-1",
  androidEventId: "event-1",
};

describe(normalizePersistedFlow.name, () => {
  it("falls back to the empty flow for anything unusable", () => {
    expect(normalizePersistedFlow(null)).toEqual(emptyFlow);
    expect(normalizePersistedFlow("not a flow")).toEqual(emptyFlow);
    expect(normalizePersistedFlow({})).toEqual(emptyFlow);
  });

  // A v1 payload predates the vocabulary action and carries no `kind`, so the
  // draft dispatcher would render neither branch if it survived.
  it("drops a legacy analysis that has no kind", () => {
    const { kind, ...legacy } = calendarAnalysis;

    expect(
      normalizePersistedFlow({
        pendingScreenshot: screenshot,
        analysis: legacy,
        pendingFinalization: finalization,
      }),
    ).toEqual({ ...emptyFlow, pendingScreenshot: screenshot });
    expect(kind).toBe("calendar");
  });

  it("round-trips a calendar flow with its pending Android event", () => {
    expect(
      normalizePersistedFlow({
        pendingScreenshot: screenshot,
        analysis: calendarAnalysis,
        vocabularySelection: null,
        pendingFinalization: finalization,
      }),
    ).toEqual({
      pendingScreenshot: screenshot,
      analysis: calendarAnalysis,
      vocabularySelection: null,
      pendingFinalization: finalization,
    });
  });

  it("round-trips a vocabulary flow with its chosen word", () => {
    expect(
      normalizePersistedFlow({
        pendingScreenshot: screenshot,
        analysis: vocabularyAnalysis,
        vocabularySelection: selection,
        pendingFinalization: null,
      }),
    ).toEqual({
      pendingScreenshot: screenshot,
      analysis: vocabularyAnalysis,
      vocabularySelection: selection,
      pendingFinalization: null,
    });
  });

  it("keeps each kind from carrying the other kind's state", () => {
    const calendarWithSelection = normalizePersistedFlow({
      analysis: calendarAnalysis,
      vocabularySelection: selection,
      pendingFinalization: finalization,
    });
    expect(calendarWithSelection.vocabularySelection).toBeNull();
    expect(calendarWithSelection.pendingFinalization).toEqual(finalization);

    const vocabularyWithEvent = normalizePersistedFlow({
      analysis: vocabularyAnalysis,
      vocabularySelection: selection,
      pendingFinalization: finalization,
    });
    expect(vocabularyWithEvent.pendingFinalization).toBeNull();
    expect(vocabularyWithEvent.vocabularySelection).toEqual(selection);
  });

  it("drops a selection whose card is missing its required fields", () => {
    expect(
      normalizePersistedFlow({
        analysis: vocabularyAnalysis,
        vocabularySelection: {
          selectedTerm: "skepticism",
          card: { term: "skepticism" },
        },
      }).vocabularySelection,
    ).toBeNull();
  });

  it("drops a screenshot with an unsupported mime type", () => {
    expect(
      normalizePersistedFlow({
        pendingScreenshot: { ...screenshot, mimeType: "image/gif" },
      }).pendingScreenshot,
    ).toBeNull();
  });
});
