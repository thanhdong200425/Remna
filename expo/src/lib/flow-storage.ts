import "expo-sqlite/localStorage/install";

import type { PersistedFlow } from "@/types/calendar";

const FLOW_KEY = "remna.calendar-flow.v1";
const CALENDAR_KEY = "remna.selected-calendar.v1";

const emptyFlow: PersistedFlow = {
  pendingScreenshot: null,
  analysis: null,
  pendingFinalization: null,
};

export function readFlow(): PersistedFlow {
  const value = localStorage.getItem(FLOW_KEY);
  if (!value) return emptyFlow;
  try {
    return { ...emptyFlow, ...(JSON.parse(value) as Partial<PersistedFlow>) };
  } catch {
    return emptyFlow;
  }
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
