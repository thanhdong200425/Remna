import {
  addMinutes,
  durationMinutes,
  formatDuration,
  parseClockTime,
  parseIsoDate,
  toClockTime,
  toIsoDate,
  toPickerDate,
} from "@/lib/calendar-datetime";

describe("parseIsoDate", () => {
  it("accepts a real calendar date", () => {
    expect(parseIsoDate("2026-09-08")).toEqual([2026, 9, 8]);
  });

  it("rejects a rolled-over date", () => {
    expect(parseIsoDate("2026-02-30")).toBeNull();
  });

  it("rejects the wrong shape", () => {
    expect(parseIsoDate("8/9/2026")).toBeNull();
    expect(parseIsoDate(null)).toBeNull();
  });
});

describe("parseClockTime", () => {
  it("accepts 24-hour time", () => {
    expect(parseClockTime("09:00")).toEqual([9, 0]);
    expect(parseClockTime("23:59")).toEqual([23, 59]);
  });

  it("rejects out-of-range values", () => {
    expect(parseClockTime("24:00")).toBeNull();
    expect(parseClockTime("9:00")).toBeNull();
  });
});

describe("toPickerDate", () => {
  it("round-trips the draft components without shifting them", () => {
    const picked = toPickerDate("2026-09-08", "09:00");
    expect(toIsoDate(picked)).toBe("2026-09-08");
    expect(toClockTime(picked)).toBe("09:00");
  });

  it("falls back to the reference date when the draft is empty", () => {
    const now = new Date(2026, 8, 5, 14, 30);
    const picked = toPickerDate(null, null, now);
    expect(toIsoDate(picked)).toBe("2026-09-05");
    expect(toClockTime(picked)).toBe("14:00");
  });

  it("keeps a valid half of the pair", () => {
    const now = new Date(2026, 8, 5, 14, 30);
    expect(toClockTime(toPickerDate("2026-09-08", null, now))).toBe("14:00");
    expect(toIsoDate(toPickerDate(null, "07:15", now))).toBe("2026-09-05");
  });
});

describe("durationMinutes", () => {
  it("measures across a day boundary", () => {
    expect(durationMinutes("2026-09-08", "23:30", "2026-09-09", "00:15")).toBe(
      45,
    );
  });

  it("is null when either side is incomplete", () => {
    expect(
      durationMinutes("2026-09-08", null, "2026-09-08", "10:00"),
    ).toBeNull();
  });

  it("is negative when the end precedes the start", () => {
    const minutes = durationMinutes(
      "2026-09-08",
      "10:00",
      "2026-09-08",
      "09:00",
    );
    expect(minutes).toBe(-60);
  });
});

describe("formatDuration", () => {
  it("formats minutes, hours and days", () => {
    expect(formatDuration(45)).toBe("45 min");
    expect(formatDuration(60)).toBe("1 hr");
    expect(formatDuration(90)).toBe("1 hr 30 min");
    expect(formatDuration(48 * 60)).toBe("2 d");
    expect(formatDuration(25 * 60)).toBe("1 d 1 hr");
  });

  it("hides a non-positive duration", () => {
    expect(formatDuration(0)).toBeNull();
    expect(formatDuration(-60)).toBeNull();
    expect(formatDuration(null)).toBeNull();
  });
});

describe("addMinutes", () => {
  it("shifts within the same day", () => {
    expect(addMinutes("2026-09-08", "09:00", 90)).toEqual({
      date: "2026-09-08",
      time: "10:30",
    });
  });

  it("rolls over midnight", () => {
    expect(addMinutes("2026-09-08", "23:30", 60)).toEqual({
      date: "2026-09-09",
      time: "00:30",
    });
  });

  it("shifts backwards", () => {
    expect(addMinutes("2026-09-08", "00:15", -30)).toEqual({
      date: "2026-09-07",
      time: "23:45",
    });
  });

  it("is null on an invalid pair", () => {
    expect(addMinutes("2026-13-01", "09:00", 30)).toBeNull();
    expect(addMinutes("2026-09-08", "9:00", 30)).toBeNull();
  });
});
