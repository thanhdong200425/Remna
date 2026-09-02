import {
  createContext,
  type PropsWithChildren,
  use,
  useCallback,
  useEffect,
  useMemo,
  useState,
} from "react";

import {
  analyzeScreenshot,
  cancelDraft,
  finalizeDraft,
  reserveDraft,
} from "@/integrations/remna-api";
import {
  createAndroidEvent,
  deleteAndroidEvent,
} from "@/integrations/android-calendar";
import { readFlow, writeFlow } from "@/lib/flow-storage";
import { deleteCachedScreenshot } from "@/lib/screenshot-intake";
import type {
  CalendarItem,
  DraftAnalysis,
  PendingScreenshot,
  PersistedFlow,
  ReservationDraft,
} from "@/types/calendar";

type CalendarFlowValue = PersistedFlow & {
  setPendingScreenshot: (pending: PendingScreenshot) => Promise<void>;
  analyze: () => Promise<{
    draft: DraftAnalysis | null;
    item: CalendarItem | null;
  }>;
  updateDraft: (draft: DraftAnalysis) => void;
  confirm: (
    calendarId: string,
    draft: ReservationDraft,
  ) => Promise<CalendarItem>;
  reject: () => Promise<void>;
};

const CalendarFlowContext = createContext<CalendarFlowValue | null>(null);

export function CalendarFlowProvider({ children }: PropsWithChildren) {
  const [flow, setFlow] = useState<PersistedFlow>(() => readFlow());

  useEffect(() => writeFlow(flow), [flow]);

  const setPendingScreenshot = useCallback(
    async (pending: PendingScreenshot) => {
      if (flow.pendingFinalization) {
        await deleteAndroidEvent(flow.pendingFinalization.androidEventId);
      }
      if (flow.analysis) await cancelDraft(flow.analysis.analysisId);
      deleteCachedScreenshot(flow.pendingScreenshot?.uri);
      setFlow({
        pendingScreenshot: pending,
        analysis: null,
        pendingFinalization: null,
      });
    },
    [flow],
  );

  const analyze = useCallback(async () => {
    if (!flow.pendingScreenshot) throw new Error("Choose a screenshot first.");
    const response = await analyzeScreenshot(flow.pendingScreenshot);
    if (response.outcome === "existing_item") {
      deleteCachedScreenshot(flow.pendingScreenshot.uri);
      setFlow({
        pendingScreenshot: null,
        analysis: null,
        pendingFinalization: null,
      });
      return { draft: null, item: response.item };
    }
    setFlow((current) => ({ ...current, analysis: response }));
    return { draft: response, item: null };
  }, [flow.pendingScreenshot]);

  const updateDraft = useCallback((analysis: DraftAnalysis) => {
    setFlow((current) => ({ ...current, analysis }));
  }, []);

  const confirm = useCallback(
    async (calendarId: string, draft: ReservationDraft) => {
      if (!flow.analysis) throw new Error("Calendar draft is missing.");
      let pending = flow.pendingFinalization;
      if (!pending) {
        const reservation = await reserveDraft(flow.analysis.analysisId, draft);
        const androidEventId = await createAndroidEvent(
          calendarId,
          reservation,
        );
        pending = {
          analysisId: flow.analysis.analysisId,
          androidCalendarId: calendarId,
          androidEventId,
        };
        setFlow((current) => ({ ...current, pendingFinalization: pending }));
        writeFlow({ ...flow, pendingFinalization: pending });
      }

      const response = await finalizeDraft(
        pending.analysisId,
        pending.androidCalendarId,
        pending.androidEventId,
      );
      deleteCachedScreenshot(flow.pendingScreenshot?.uri);
      setFlow({
        pendingScreenshot: null,
        analysis: null,
        pendingFinalization: null,
      });
      return response.item;
    },
    [flow],
  );

  const reject = useCallback(async () => {
    if (flow.pendingFinalization) {
      await deleteAndroidEvent(flow.pendingFinalization.androidEventId);
    }
    if (flow.analysis) await cancelDraft(flow.analysis.analysisId);
    deleteCachedScreenshot(flow.pendingScreenshot?.uri);
    setFlow({
      pendingScreenshot: null,
      analysis: null,
      pendingFinalization: null,
    });
  }, [flow]);

  const value = useMemo<CalendarFlowValue>(
    () => ({
      ...flow,
      setPendingScreenshot,
      analyze,
      updateDraft,
      confirm,
      reject,
    }),
    [flow, setPendingScreenshot, analyze, updateDraft, confirm, reject],
  );

  return <CalendarFlowContext value={value}>{children}</CalendarFlowContext>;
}

export function useCalendarFlow(): CalendarFlowValue {
  const value = use(CalendarFlowContext);
  if (!value) throw new Error("CalendarFlowProvider is missing.");
  return value;
}
