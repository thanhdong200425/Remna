import { readFlow, writeFlow } from "@/lib/flow-storage";
import { emptyFlow } from "@/lib/persisted-flow";

jest.mock("expo-sqlite/localStorage/install", () => ({}), { virtual: true });

const FLOW_KEY = "remna.analysis-flow.v2";
const LEGACY_FLOW_KEY = "remna.calendar-flow.v1";

const screenshot = {
  uri: "file:///cache/remna-calendar/a.png",
  name: "a.png",
  mimeType: "image/png" as const,
  idempotencyKey: "550e8400-e29b-41d4-a716-446655440000",
};

const finalization = {
  analysisId: "analysis-1",
  androidCalendarId: "cal-1",
  androidEventId: "event-1",
};

// v1 predates the vocabulary action, so its analysis carries no `kind`.
const legacyFlow = {
  pendingScreenshot: screenshot,
  analysis: {
    outcome: "draft",
    reused: false,
    analysisId: "analysis-1",
    expiresAt: "2026-09-05T00:00:00.000Z",
    draft: { title: "Team planning", timeZone: "Asia/Ho_Chi_Minh" },
  },
  pendingFinalization: finalization,
};

const store = new Map<string, string>();
const storage = {
  getItem: jest.fn((key: string) => store.get(key) ?? null),
  setItem: jest.fn((key: string, value: string) => {
    store.set(key, value);
  }),
  removeItem: jest.fn((key: string) => {
    store.delete(key);
  }),
};

beforeEach(() => {
  store.clear();
  jest.clearAllMocks();
  Object.defineProperty(globalThis, "localStorage", {
    configurable: true,
    value: storage,
  });
});

describe(readFlow.name, () => {
  it("returns the empty flow when nothing was ever stored", () => {
    expect(readFlow()).toEqual(emptyFlow);
  });

  // The v1 flow names an Android event Remna already created. Dropping it
  // leaves that event orphaned in the user's calendar with no way back to it.
  it("migrates a v1 flow so its pending Android event stays recoverable", () => {
    store.set(LEGACY_FLOW_KEY, JSON.stringify(legacyFlow));

    expect(readFlow()).toEqual({
      pendingScreenshot: screenshot,
      analysis: { ...legacyFlow.analysis, kind: "calendar" },
      vocabularySelection: null,
      pendingFinalization: finalization,
    });

    expect(store.has(LEGACY_FLOW_KEY)).toBe(false);
    expect(JSON.parse(store.get(FLOW_KEY) ?? "null")).toMatchObject({
      pendingFinalization: finalization,
    });
  });

  it("migrates once, leaving later reads to the v2 flow alone", () => {
    store.set(LEGACY_FLOW_KEY, JSON.stringify(legacyFlow));
    readFlow();
    jest.clearAllMocks();

    expect(readFlow()).toEqual({
      pendingScreenshot: screenshot,
      analysis: { ...legacyFlow.analysis, kind: "calendar" },
      vocabularySelection: null,
      pendingFinalization: finalization,
    });

    expect(storage.setItem).not.toHaveBeenCalled();
    expect(storage.removeItem).not.toHaveBeenCalled();
  });

  it("prefers a v2 flow over a legacy one and never migrates over it", () => {
    const flow = { ...emptyFlow, pendingScreenshot: screenshot };
    writeFlow(flow);
    store.set(LEGACY_FLOW_KEY, JSON.stringify(legacyFlow));
    jest.clearAllMocks();

    expect(readFlow()).toEqual(flow);
    expect(storage.setItem).not.toHaveBeenCalled();
  });

  it("clears an unreadable legacy flow instead of rereading it", () => {
    store.set(LEGACY_FLOW_KEY, "{not json");

    expect(readFlow()).toEqual(emptyFlow);
    expect(store.has(LEGACY_FLOW_KEY)).toBe(false);
  });
});
