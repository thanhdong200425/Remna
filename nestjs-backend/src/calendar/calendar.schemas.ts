import { z } from 'zod';

export const calendarFieldSchema = z.enum([
  'title',
  'startDate',
  'startTime',
  'endDate',
  'endTime',
  'timeZone',
  'location',
  'notes',
  'reminderMinutesBeforeStart',
]);

export const calendarWarningSchema = z.enum([
  'multiple_events',
  'past_start',
  'all_day_needs_time',
  'recurrence_reduced_to_single',
]);

const nullableDate = z
  .string()
  .regex(/^\d{4}-\d{2}-\d{2}$/)
  .nullable();
const nullableTime = z
  .string()
  .regex(/^([01]\d|2[0-3]):[0-5]\d$/)
  .nullable();

export const agentExtractionSchema = z.object({
  kind: z.enum(['calendar', 'unsupported']),
  unsupportedReason: z.enum(['not_calendar', 'unreadable']).nullable(),
  unsupportedMessage: z.string().max(300).nullable(),
  title: z.string().max(200).nullable(),
  startDate: nullableDate,
  startTime: nullableTime,
  endDate: nullableDate,
  endTime: nullableTime,
  durationMinutes: z.number().int().positive().max(10_080).nullable(),
  timeZone: z.string().max(100).nullable(),
  location: z.string().max(500).nullable(),
  notes: z.string().max(5_000).nullable(),
  reminderMinutesBeforeStart: z.number().int().min(0).max(10_080).nullable(),
  needsReviewFields: z.array(calendarFieldSchema),
  multipleEventsDetected: z.boolean(),
  allDayDetected: z.boolean(),
  recurrenceDetected: z.boolean(),
});

export const calendarDraftSchema = z.object({
  title: z.string().trim().max(200).nullable(),
  startDate: nullableDate,
  startTime: nullableTime,
  endDate: nullableDate,
  endTime: nullableTime,
  timeZone: z.string().min(1).max(100),
  location: z.string().trim().max(500).nullable(),
  notes: z.string().trim().max(5_000).nullable(),
  reminderMinutesBeforeStart: z.number().int().min(0).max(10_080).nullable(),
  needsReviewFields: z.array(calendarFieldSchema),
  warnings: z.array(calendarWarningSchema),
});

export const reservationDraftSchema = calendarDraftSchema.omit({
  needsReviewFields: true,
  warnings: true,
});

export const analysisContextSchema = z.object({
  now: z.iso.datetime({ offset: true }),
  timeZone: z.string().min(1).max(100),
  locale: z.string().min(2).max(35),
});

export const finalizeCalendarItemSchema = z.object({
  androidCalendarId: z.string().min(1).max(500),
  androidEventId: z.string().min(1).max(500),
});

export type AgentExtraction = z.infer<typeof agentExtractionSchema>;
export type AnalysisContext = z.infer<typeof analysisContextSchema>;
export type CalendarDraft = z.infer<typeof calendarDraftSchema>;
export type ReservationDraft = z.infer<typeof reservationDraftSchema>;
export type CalendarWarning = z.infer<typeof calendarWarningSchema>;
