import type { Href } from "expo-router";

import type { SavedItem } from "@/types/analysis";

export function savedItemHref(saved: SavedItem): Href {
  return (
    saved.kind === "calendar"
      ? `/calendar-item/${saved.item.id}`
      : `/vocabulary-item/${saved.item.id}`
  ) as Href;
}

export function savedItemTitle(saved: SavedItem): string {
  return saved.kind === "calendar" ? saved.item.title : saved.item.term;
}

export function savedItemSubtitle(saved: SavedItem): string {
  if (saved.kind === "vocabulary") {
    const parts = [saved.item.partOfSpeech, saved.item.definition].filter(
      Boolean,
    );
    return parts.join(" · ");
  }
  return new Intl.DateTimeFormat(undefined, {
    dateStyle: "medium",
    timeStyle: "short",
    timeZone: saved.item.timeZone,
  }).format(new Date(saved.item.startAt));
}
