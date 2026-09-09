import "expo-sqlite/localStorage/install";

import { emptyFlow, normalizePersistedFlow } from "@/lib/persisted-flow";
import type { PersistedFlow } from "@/types/analysis";

const FLOW_KEY = "remna.analysis-flow.v2";
const LEGACY_FLOW_KEY = "remna.calendar-flow.v1";
const CALENDAR_KEY = "remna.selected-calendar.v1";

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null;
}

/**
 * v1 predates the vocabulary action, so its analysis carries no `kind` and
 * normalization would drop the whole flow — including a `pendingFinalization`
 * naming an Android event Remna had already created but not yet finalized.
 * Losing that leaves the event orphaned in the user's calendar forever, so the
 * only kind v1 could hold is stamped on and the flow is kept.
 */
function asAnalysisFlow(raw: unknown): unknown {
  if (!isRecord(raw) || !isRecord(raw.analysis) || "kind" in raw.analysis) {
    return raw;
  }
  return { ...raw, analysis: { ...raw.analysis, kind: "calendar" } };
}

function parseFlow(
  value: string,
  migrate: (raw: unknown) => unknown = (raw) => raw,
): PersistedFlow {
  try {
    return normalizePersistedFlow(migrate(JSON.parse(value)));
  } catch {
    return emptyFlow;
  }
}

/** Runs once: the v2 flow it writes is what every later read finds. */
function migrateLegacyFlow(): PersistedFlow {
  const legacy = localStorage.getItem(LEGACY_FLOW_KEY);
  if (legacy === null) return emptyFlow;

  const flow = parseFlow(legacy, asAnalysisFlow);
  writeFlow(flow);
  localStorage.removeItem(LEGACY_FLOW_KEY);
  return flow;
}

export function readFlow(): PersistedFlow {
  const value = localStorage.getItem(FLOW_KEY);
  return value === null ? migrateLegacyFlow() : parseFlow(value);
}

export function writeFlow(flow: PersistedFlow): void {
  localStorage.setItem(FLOW_KEY, JSON.stringify(flow));
}

export function readSelectedCalendar(): string | null {
  return localStorage.getItem(CALENDAR_KEY);
}

export function writeSelectedCalendar(id: string): void {
  localStorage.setItem(CALENDAR_KEY, id);
}
