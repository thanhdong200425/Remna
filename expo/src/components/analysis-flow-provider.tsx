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
  createAndroidEvent,
  deleteAndroidEvent,
} from "@/integrations/android-calendar";
import {
  analyzeScreenshot,
  cancelDraft,
  finalizeCalendarDraft,
  finalizeVocabularyDraft,
  reserveDraft,
  submitTypedTerm,
} from "@/integrations/remna-api";
import { readFlow, writeFlow } from "@/lib/flow-storage";
import { emptyFlow } from "@/lib/persisted-flow";
import { deleteCachedScreenshot } from "@/lib/screenshot-intake";
import type {
  DraftAnalysis,
  PendingScreenshot,
  PersistedFlow,
  SavedItem,
} from "@/types/analysis";
import type { CalendarItem, ReservationDraft } from "@/types/calendar";
import type {
  VocabularyCandidate,
  VocabularyCard,
  VocabularyItem,
} from "@/types/vocabulary";

type AnalysisFlowValue = PersistedFlow & {
  setPendingScreenshot: (pending: PendingScreenshot) => Promise<void>;
  analyze: () => Promise<{
    draft: DraftAnalysis | null;
    item: SavedItem | null;
  }>;
  updateDraft: (analysis: DraftAnalysis) => void;
  selectCandidate: (candidate: VocabularyCandidate) => void;
  updateCard: (card: VocabularyCard) => void;
  /** Returns false when the looked-up word did not become the selection. */
  submitTerm: (term: string) => Promise<boolean>;
  confirmCalendar: (
    calendarId: string,
    draft: ReservationDraft,
  ) => Promise<CalendarItem>;
  confirmVocabulary: () => Promise<VocabularyItem>;
  reject: () => Promise<void>;
};

function cardOf(candidate: VocabularyCandidate): VocabularyCard {
  return {
    term: candidate.term,
    definition: candidate.definition,
    partOfSpeech: candidate.partOfSpeech,
    pronunciation: candidate.pronunciation,
    example: candidate.example,
  };
}

const AnalysisFlowContext = createContext<AnalysisFlowValue | null>(null);

export function AnalysisFlowProvider({ children }: PropsWithChildren) {
  const [flow, setFlow] = useState<PersistedFlow>(() => readFlow());

  useEffect(() => writeFlow(flow), [flow]);

  const setPendingScreenshot = useCallback(
    async (pending: PendingScreenshot) => {
      if (flow.pendingFinalization) {
        await deleteAndroidEvent(flow.pendingFinalization.androidEventId);
      }
      if (flow.analysis) await cancelDraft(flow.analysis.analysisId);
      deleteCachedScreenshot(flow.pendingScreenshot?.uri);
      setFlow({ ...emptyFlow, pendingScreenshot: pending });
    },
    [flow],
  );

  const analyze = useCallback(async () => {
    if (!flow.pendingScreenshot) throw new Error("Choose a screenshot first.");
    const response = await analyzeScreenshot(flow.pendingScreenshot);
    if (response.outcome === "existing_item") {
      deleteCachedScreenshot(flow.pendingScreenshot.uri);
      setFlow(emptyFlow);
      return {
        draft: null,
        item: { kind: response.kind, item: response.item } as SavedItem,
      };
    }
    setFlow((current) => ({ ...current, analysis: response }));
    return { draft: response, item: null };
  }, [flow.pendingScreenshot]);

  const updateDraft = useCallback((analysis: DraftAnalysis) => {
    setFlow((current) => ({ ...current, analysis }));
  }, []);

  const selectCandidate = useCallback((candidate: VocabularyCandidate) => {
    setFlow((current) => ({
      ...current,
      vocabularySelection: {
        selectedTerm: candidate.term,
        card: cardOf(candidate),
      },
    }));
  }, []);

  const updateCard = useCallback((card: VocabularyCard) => {
    setFlow((current) =>
      current.vocabularySelection
        ? {
            ...current,
            vocabularySelection: { ...current.vocabularySelection, card },
          }
        : current,
    );
  }, []);

  const submitTerm = useCallback(
    async (term: string) => {
      if (flow.analysis?.kind !== "vocabulary") {
        throw new Error("Vocabulary draft is missing.");
      }
      const response = await submitTypedTerm(flow.analysis.analysisId, term);
      const selected = response.draft.candidates.find(
        (candidate) => candidate.term === response.draft.selectedTerm,
      );
      setFlow((current) =>
        current.analysis?.kind === "vocabulary"
          ? {
              ...current,
              analysis: { ...current.analysis, draft: response.draft },
              vocabularySelection: selected
                ? { selectedTerm: selected.term, card: cardOf(selected) }
                : current.vocabularySelection,
            }
          : current,
      );
      return selected !== undefined;
    },
    [flow.analysis],
  );

  const confirmCalendar = useCallback(
    async (calendarId: string, draft: ReservationDraft) => {
      if (flow.analysis?.kind !== "calendar") {
        throw new Error("Calendar draft is missing.");
      }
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

      const response = await finalizeCalendarDraft(
        pending.analysisId,
        pending.androidCalendarId,
        pending.androidEventId,
      );
      deleteCachedScreenshot(flow.pendingScreenshot?.uri);
      setFlow(emptyFlow);
      return response.item;
    },
    [flow],
  );

  const confirmVocabulary = useCallback(async () => {
    if (flow.analysis?.kind !== "vocabulary" || !flow.vocabularySelection) {
      throw new Error("Choose a word first.");
    }
    const response = await finalizeVocabularyDraft(
      flow.analysis.analysisId,
      flow.vocabularySelection.card,
    );
    deleteCachedScreenshot(flow.pendingScreenshot?.uri);
    setFlow(emptyFlow);
    return response.item;
  }, [flow]);

  const reject = useCallback(async () => {
    if (flow.pendingFinalization) {
      await deleteAndroidEvent(flow.pendingFinalization.androidEventId);
    }
    if (flow.analysis) await cancelDraft(flow.analysis.analysisId);
    deleteCachedScreenshot(flow.pendingScreenshot?.uri);
    setFlow(emptyFlow);
  }, [flow]);

  const value = useMemo<AnalysisFlowValue>(
    () => ({
      ...flow,
      setPendingScreenshot,
      analyze,
      updateDraft,
      selectCandidate,
      updateCard,
      submitTerm,
      confirmCalendar,
      confirmVocabulary,
      reject,
    }),
    [
      flow,
      setPendingScreenshot,
      analyze,
      updateDraft,
      selectCandidate,
      updateCard,
      submitTerm,
      confirmCalendar,
      confirmVocabulary,
      reject,
    ],
  );

  return <AnalysisFlowContext value={value}>{children}</AnalysisFlowContext>;
}

export function useAnalysisFlow(): AnalysisFlowValue {
  const value = use(AnalysisFlowContext);
  if (!value) throw new Error("AnalysisFlowProvider is missing.");
  return value;
}
