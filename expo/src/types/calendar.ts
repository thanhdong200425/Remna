export type CalendarField =
  | "title"
  | "startDate"
  | "startTime"
  | "endDate"
  | "endTime"
  | "timeZone"
  | "location"
  | "notes"
  | "reminderMinutesBeforeStart";

export type CalendarWarning =
  | "multiple_events"
  | "past_start"
  | "all_day_needs_time"
  | "recurrence_reduced_to_single";

export type CalendarDraft = {
  title: string | null;
  startDate: string | null;
  startTime: string | null;
  endDate: string | null;
  endTime: string | null;
  timeZone: string;
  location: string | null;
  notes: string | null;
  reminderMinutesBeforeStart: number | null;
  needsReviewFields: CalendarField[];
  warnings: CalendarWarning[];
};

export type ReservationDraft = Omit<
  CalendarDraft,
  "needsReviewFields" | "warnings"
>;

export type CalendarItem = {
  id: string;
  title: string;
  startAt: string;
  endAt: string;
  timeZone: string;
  location: string | null;
  notes: string | null;
  reminderMinutesBeforeStart: number | null;
  androidCalendarId: string;
  androidEventId: string;
  createdAt: string;
  screenshot?: { url: string; accessToken: string };
};

export type CalendarItemEnvelope = {
  outcome: "existing_item";
  kind: "calendar";
  reused: true;
  item: CalendarItem;
};

export type ReservationResponse = {
  analysisId: string;
  kind: "calendar";
  status: "reserved";
  draft: ReservationDraft;
  startAt: string;
  endAt: string;
};
