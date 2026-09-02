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

export type PendingScreenshot = {
  uri: string;
  name: string;
  mimeType: "image/png" | "image/jpeg" | "image/webp";
  idempotencyKey: string;
};

export type DraftAnalysis = {
  outcome: "draft";
  reused: boolean;
  analysisId: string;
  expiresAt: string;
  draft: CalendarDraft;
};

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
  reused: true;
  item: CalendarItem;
};

export type AnalyzeResponse = DraftAnalysis | CalendarItemEnvelope;

export type ReservationResponse = {
  analysisId: string;
  status: "reserved";
  draft: ReservationDraft;
  startAt: string;
  endAt: string;
};

export type PersistedFlow = {
  pendingScreenshot: PendingScreenshot | null;
  analysis: DraftAnalysis | null;
  pendingFinalization: {
    analysisId: string;
    androidCalendarId: string;
    androidEventId: string;
  } | null;
};
