import { useEffect } from "react";
import { router, usePathname, type Href } from "expo-router";

import { useAnalysisFlow } from "@/components/analysis-flow-provider";
import { CalendarDraftCard } from "@/components/calendar-draft-card";
import { VocabularyDraftCard } from "@/components/vocabulary-draft-card";

export function DraftScreen() {
  const flow = useAnalysisFlow();
  const analysis = flow.analysis;
  const selection = flow.vocabularySelection;
  const pathname = usePathname();

  useEffect(() => {
    // Confirming a draft clears the flow on its way to the saved item, so this
    // guard must not fire once that navigation has started — it would race it
    // and bounce the user home. Only an arrival that this screen cannot render
    // redirects.
    if (pathname !== "/draft") return;
    if (!analysis) {
      router.replace("/");
      return;
    }
    if (analysis.kind === "vocabulary" && !selection) {
      router.replace("/choose-word" as Href);
    }
  }, [analysis, selection, pathname]);

  if (!analysis) return null;
  if (analysis.kind === "calendar") {
    return <CalendarDraftCard analysis={analysis} />;
  }
  if (!selection) return null;
  return <VocabularyDraftCard analysis={analysis} selection={selection} />;
}
