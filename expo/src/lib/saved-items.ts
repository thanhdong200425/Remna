import type { SavedItem } from "@/types/analysis";
import type { CalendarItem } from "@/types/calendar";
import type { VocabularyItem } from "@/types/vocabulary";

/** One list for both actions, newest saved first. */
export function mergeSavedItems(
  calendar: CalendarItem[],
  vocabulary: VocabularyItem[],
): SavedItem[] {
  const items: SavedItem[] = [
    ...calendar.map((item): SavedItem => ({ kind: "calendar", item })),
    ...vocabulary.map((item): SavedItem => ({ kind: "vocabulary", item })),
  ];

  return items.sort(
    (left, right) =>
      Date.parse(right.item.createdAt) - Date.parse(left.item.createdAt),
  );
}
