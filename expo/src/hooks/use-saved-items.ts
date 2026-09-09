import { useCallback, useState } from "react";
import { useFocusEffect } from "expo-router";

import {
  listCalendarItems,
  listVocabularyItems,
} from "@/integrations/remna-api";
import { mergeSavedItems } from "@/lib/saved-items";
import type { SavedItem } from "@/types/analysis";

export function useSavedItems() {
  const [items, setItems] = useState<SavedItem[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const [calendar, vocabulary] = await Promise.all([
        listCalendarItems(),
        listVocabularyItems(),
      ]);
      setItems(
        mergeSavedItems(
          calendar.map((entry) => entry.item),
          vocabulary.map((entry) => entry.item),
        ),
      );
      setError(null);
    } catch (caught) {
      setError(
        caught instanceof Error
          ? caught.message
          : "Could not load saved items.",
      );
    } finally {
      setLoading(false);
    }
  }, []);

  useFocusEffect(
    useCallback(() => {
      void load();
    }, [load]),
  );

  return { items, loading, error, reload: load };
}
