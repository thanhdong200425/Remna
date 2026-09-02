import type { CalendarDraft, CalendarField } from "@/types/calendar";

export type CalendarDraftErrors = Partial<Record<CalendarField, string>>;

function isValidDate(value: string | null): value is string {
  if (!value || !/^\d{4}-\d{2}-\d{2}$/.test(value)) return false;
  const date = new Date(`${value}T00:00:00.000Z`);
  return (
    !Number.isNaN(date.valueOf()) && date.toISOString().slice(0, 10) === value
  );
}

function isValidTime(value: string | null): value is string {
  return Boolean(value && /^([01]\d|2[0-3]):[0-5]\d$/.test(value));
}

function isValidTimeZone(value: string): boolean {
  try {
    new Intl.DateTimeFormat("en", { timeZone: value }).format();
    return true;
  } catch {
    return false;
  }
}

export function validateCalendarDraft(
  draft: CalendarDraft,
): CalendarDraftErrors {
  const errors: CalendarDraftErrors = {};
  const title = draft.title?.trim() ?? "";
  if (!title) errors.title = "Title is required.";
  else if (title.length > 200) errors.title = "Use 200 characters or fewer.";

  if (!draft.startDate) errors.startDate = "Start date is required.";
  else if (!isValidDate(draft.startDate)) errors.startDate = "Use YYYY-MM-DD.";
  if (!draft.startTime) errors.startTime = "Start time is required.";
  else if (!isValidTime(draft.startTime))
    errors.startTime = "Use 24-hour HH:mm.";
  if (!draft.endDate) errors.endDate = "End date is required.";
  else if (!isValidDate(draft.endDate)) errors.endDate = "Use YYYY-MM-DD.";
  if (!draft.endTime) errors.endTime = "End time is required.";
  else if (!isValidTime(draft.endTime)) errors.endTime = "Use 24-hour HH:mm.";

  if (!isValidTimeZone(draft.timeZone)) {
    errors.timeZone = "Enter a valid IANA timezone.";
  }
  if ((draft.location?.length ?? 0) > 500) {
    errors.location = "Use 500 characters or fewer.";
  }
  if ((draft.notes?.length ?? 0) > 5_000) {
    errors.notes = "Use 5,000 characters or fewer.";
  }
  if (
    draft.reminderMinutesBeforeStart !== null &&
    (!Number.isInteger(draft.reminderMinutesBeforeStart) ||
      draft.reminderMinutesBeforeStart < 0 ||
      draft.reminderMinutesBeforeStart > 10_080)
  ) {
    errors.reminderMinutesBeforeStart = "Enter 0 to 10,080 minutes.";
  }

  if (
    !errors.startDate &&
    !errors.startTime &&
    !errors.endDate &&
    !errors.endTime &&
    `${draft.endDate}T${draft.endTime}` <=
      `${draft.startDate}T${draft.startTime}`
  ) {
    errors.endTime = "End must be after start.";
  }

  return errors;
}
