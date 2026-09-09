import type { SavedItem } from "@/types/analysis";

export type LibraryFilter = "all" | "calendar" | "vocabulary";

export type LibraryGroup = { label: string; items: SavedItem[] };

const WEEK_MS = 7 * 24 * 60 * 60 * 1000;

/** Every field a search should reach, joined so matching stays one pass. */
export function searchableText(saved: SavedItem): string {
  const fields =
    saved.kind === "calendar"
      ? [saved.item.title, saved.item.location, saved.item.notes]
      : [
          saved.item.term,
          saved.item.definition,
          saved.item.partOfSpeech,
          saved.item.example,
          saved.item.sourceSentence,
        ];
  return fields.filter(Boolean).join(" ").toLocaleLowerCase();
}

export function filterSavedItems(
  items: SavedItem[],
  filter: LibraryFilter,
  query: string,
): SavedItem[] {
  const needle = query.trim().toLocaleLowerCase();
  return items.filter((saved) => {
    if (filter !== "all" && saved.kind !== filter) return false;
    if (!needle) return true;
    return searchableText(saved).includes(needle);
  });
}

/**
 * Two buckets only: what arrived in the last seven days, and everything else.
 * Empty buckets are dropped so the list never renders a heading with no rows.
 */
export function groupSavedItems(
  items: SavedItem[],
  now: Date = new Date(),
): LibraryGroup[] {
  const cutoff = now.valueOf() - WEEK_MS;
  const recent: SavedItem[] = [];
  const earlier: SavedItem[] = [];

  for (const saved of items) {
    const created = Date.parse(saved.item.createdAt);
    if (Number.isFinite(created) && created >= cutoff) recent.push(saved);
    else earlier.push(saved);
  }

  return [
    { label: "This week", items: recent },
    { label: "Earlier", items: earlier },
  ].filter((group) => group.items.length > 0);
}

export function countByKind(items: SavedItem[]): {
  calendar: number;
  vocabulary: number;
} {
  return {
    calendar: items.filter((saved) => saved.kind === "calendar").length,
    vocabulary: items.filter((saved) => saved.kind === "vocabulary").length,
  };
}
