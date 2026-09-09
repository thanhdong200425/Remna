import {
  countByKind,
  filterSavedItems,
  groupSavedItems,
} from "@/lib/library-grouping";
import type { SavedItem } from "@/types/analysis";

function event(
  id: string,
  title: string,
  createdAt: string,
  location: string | null = null,
): SavedItem {
  return {
    kind: "calendar",
    item: {
      id,
      title,
      startAt: "2026-09-08T02:00:00.000Z",
      endAt: "2026-09-08T03:00:00.000Z",
      timeZone: "Asia/Ho_Chi_Minh",
      location,
      notes: null,
      reminderMinutesBeforeStart: 30,
      androidCalendarId: "1",
      androidEventId: "2",
      createdAt,
    },
  };
}

function word(id: string, term: string, createdAt: string): SavedItem {
  return {
    kind: "vocabulary",
    item: {
      id,
      term,
      definition: "Present everywhere at once.",
      partOfSpeech: "adjective",
      pronunciation: null,
      example: null,
      sourceSentence: null,
      createdAt,
    },
  };
}

const NOW = new Date("2026-09-05T00:00:00.000Z");

describe("filterSavedItems", () => {
  const items = [
    event("1", "Dentist", "2026-09-04T00:00:00.000Z", "Smile Dental"),
    word("2", "ubiquitous", "2026-09-03T00:00:00.000Z"),
  ];

  it("keeps everything when the filter is all and the query is blank", () => {
    expect(filterSavedItems(items, "all", "  ")).toHaveLength(2);
  });

  it("filters by kind", () => {
    expect(filterSavedItems(items, "calendar", "")).toEqual([items[0]]);
    expect(filterSavedItems(items, "vocabulary", "")).toEqual([items[1]]);
  });

  it("searches case-insensitively across secondary fields", () => {
    expect(filterSavedItems(items, "all", "SMILE")).toEqual([items[0]]);
    expect(filterSavedItems(items, "all", "everywhere")).toEqual([items[1]]);
  });

  it("applies kind and query together", () => {
    expect(filterSavedItems(items, "vocabulary", "dentist")).toEqual([]);
  });
});

describe("groupSavedItems", () => {
  it("splits on the seven-day boundary", () => {
    const groups = groupSavedItems(
      [
        event("1", "Recent", "2026-09-04T00:00:00.000Z"),
        event("2", "Old", "2026-08-01T00:00:00.000Z"),
      ],
      NOW,
    );
    expect(groups.map((group) => group.label)).toEqual([
      "This week",
      "Earlier",
    ]);
    expect(groups[0].items).toHaveLength(1);
    expect(groups[1].items).toHaveLength(1);
  });

  it("drops an empty bucket", () => {
    const groups = groupSavedItems(
      [event("1", "Recent", "2026-09-04T00:00:00.000Z")],
      NOW,
    );
    expect(groups).toHaveLength(1);
    expect(groups[0].label).toBe("This week");
  });

  it("treats an unparsable timestamp as earlier", () => {
    const groups = groupSavedItems([event("1", "Broken", "not-a-date")], NOW);
    expect(groups[0].label).toBe("Earlier");
  });
});

describe("countByKind", () => {
  it("counts each kind", () => {
    expect(
      countByKind([
        event("1", "Dentist", "2026-09-04T00:00:00.000Z"),
        word("2", "ubiquitous", "2026-09-03T00:00:00.000Z"),
        word("3", "serendipity", "2026-09-02T00:00:00.000Z"),
      ]),
    ).toEqual({ calendar: 1, vocabulary: 2 });
  });
});
