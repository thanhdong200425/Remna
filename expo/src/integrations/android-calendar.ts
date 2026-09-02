import * as Calendar from "expo-calendar";

import type { ReservationDraft, ReservationResponse } from "@/types/calendar";

export type WritableCalendar = {
  id: string;
  title: string;
  color?: string;
  isPrimary: boolean;
};

export async function listWritableCalendars(): Promise<WritableCalendar[]> {
  const permission = await Calendar.requestCalendarPermissions();
  if (!permission.granted) throw new Error("Calendar permission is required.");
  const calendars = await Calendar.getCalendars();
  return calendars
    .filter(
      (calendar) =>
        calendar.allowsModifications &&
        calendar.isVisible !== false &&
        calendar.isSynced !== false,
    )
    .map((calendar) => ({
      id: calendar.id,
      title: calendar.title,
      color: calendar.color,
      isPrimary: calendar.isPrimary === true,
    }))
    .sort((left, right) => Number(right.isPrimary) - Number(left.isPrimary));
}

export async function createAndroidEvent(
  calendarId: string,
  reservation: ReservationResponse,
): Promise<string> {
  const calendar = await Calendar.ExpoCalendar.get(calendarId);
  const draft: ReservationDraft = reservation.draft;
  const event = await calendar.createEvent({
    title: draft.title ?? "",
    startDate: new Date(reservation.startAt),
    endDate: new Date(reservation.endAt),
    timeZone: draft.timeZone,
    location: draft.location ?? undefined,
    notes: draft.notes ?? undefined,
    alarms:
      draft.reminderMinutesBeforeStart === null
        ? []
        : [{ relativeOffset: -draft.reminderMinutesBeforeStart }],
  });
  return event.id;
}

export async function deleteAndroidEvent(eventId: string): Promise<void> {
  const permission = await Calendar.getCalendarPermissions();
  if (!permission.granted) throw new Error("Calendar permission is required.");
  try {
    const event = await Calendar.ExpoCalendarEvent.get(eventId);
    await event.delete();
  } catch (error) {
    const message = error instanceof Error ? error.message.toLowerCase() : "";
    if (message.includes("not found") || message.includes("does not exist"))
      return;
    throw error;
  }
}

export async function openAndroidEvent(eventId: string): Promise<void> {
  const event = await Calendar.ExpoCalendarEvent.get(eventId);
  await event.openInCalendar();
}
