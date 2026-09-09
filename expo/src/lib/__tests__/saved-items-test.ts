import { mergeSavedItems } from "@/lib/saved-items";
import type { CalendarItem } from "@/types/calendar";
import type { VocabularyItem } from "@/types/vocabulary";

const event = (id: string, createdAt: string): CalendarItem => ({
  id,
  title: `Event ${id}`,
  startAt: "2026-09-02T02:30:00.000Z",
  endAt: "2026-09-02T03:30:00.000Z",
  timeZone: "Asia/Ho_Chi_Minh",
  location: null,
  notes: null,
  reminderMinutesBeforeStart: null,
  androidCalendarId: "cal-1",
  androidEventId: `event-${id}`,
  createdAt,
});

const word = (id: string, createdAt: string): VocabularyItem => ({
  id,
  term: `Word ${id}`,
  definition: "A definition.",
  partOfSpeech: null,
  pronunciation: null,
  example: null,
  sourceSentence: null,
  createdAt,
});

describe(mergeSavedItems.name, () => {
  it("interleaves both kinds newest saved first", () => {
    const merged = mergeSavedItems(
      [
        event("a", "2026-09-01T00:00:00.000Z"),
        event("c", "2026-09-03T00:00:00.000Z"),
      ],
      [
        word("b", "2026-09-02T00:00:00.000Z"),
        word("d", "2026-09-04T00:00:00.000Z"),
      ],
    );

    expect(merged.map((entry) => [entry.kind, entry.item.id])).toEqual([
      ["vocabulary", "d"],
      ["calendar", "c"],
      ["vocabulary", "b"],
      ["calendar", "a"],
    ]);
  });

  it("handles either side being empty", () => {
    expect(mergeSavedItems([], [])).toEqual([]);
    expect(
      mergeSavedItems([event("a", "2026-09-01T00:00:00.000Z")], []),
    ).toEqual([
      { kind: "calendar", item: expect.objectContaining({ id: "a" }) },
    ]);
  });
});
