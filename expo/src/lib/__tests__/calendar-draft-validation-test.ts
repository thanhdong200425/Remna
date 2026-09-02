import { validateCalendarDraft } from "@/lib/calendar-draft-validation";
import type { CalendarDraft } from "@/types/calendar";

const validDraft = (overrides: Partial<CalendarDraft> = {}): CalendarDraft => ({
  title: "Team planning",
  startDate: "2026-09-02",
  startTime: "09:30",
  endDate: "2026-09-02",
  endTime: "10:30",
  timeZone: "Asia/Ho_Chi_Minh",
  location: null,
  notes: null,
  reminderMinutesBeforeStart: null,
  needsReviewFields: [],
  warnings: [],
  ...overrides,
});

describe(validateCalendarDraft.name, () => {
  it("accepts a complete reviewed draft", () => {
    expect(validateCalendarDraft(validDraft())).toEqual({});
  });

  it("requires title, date, and time without inventing values", () => {
    expect(
      validateCalendarDraft(
        validDraft({ title: null, startDate: null, startTime: null }),
      ),
    ).toMatchObject({
      title: "Title is required.",
      startDate: "Start date is required.",
      startTime: "Start time is required.",
    });
  });

  it("rejects invalid dates, timezones, reminders, and end ordering", () => {
    expect(
      validateCalendarDraft(
        validDraft({
          startDate: "2026-02-30",
          timeZone: "Local time",
          reminderMinutesBeforeStart: 10_081,
        }),
      ),
    ).toMatchObject({
      startDate: "Use YYYY-MM-DD.",
      timeZone: "Enter a valid IANA timezone.",
      reminderMinutesBeforeStart: "Enter 0 to 10,080 minutes.",
    });

    expect(
      validateCalendarDraft(validDraft({ endTime: "09:00" })),
    ).toMatchObject({ endTime: "End must be after start." });
  });
});
