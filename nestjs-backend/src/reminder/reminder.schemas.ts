import { z } from 'zod';
import { localDateSchema, localTimeSchema } from '../analysis/local-date-time';

/** The most reminders one draft holds. */
export const MAX_REMINDERS = 5;

/**
 * One reminder. The agent returns this shape, the draft stores it, and the
 * app sends it back in `finalize` with the values the user saw and edited.
 *
 * A draft can miss the date or the time, so the user adds them on the review
 * screen. `finalize` needs a title, a date and a time.
 */
export const reminderCardSchema = z.object({
  title: z.string().max(200).nullable(),
  date: localDateSchema,
  time: localTimeSchema,
  note: z.string().max(1_000).nullable(),
});

/**
 * `Analysis.draft` of a reminder: 1 to 5 reminders, the main one first, and
 * the time zone of the phone at the analysis. The date and time are
 * wall-clock values in that zone.
 */
export const reminderDraftSchema = z.object({
  candidates: z.array(reminderCardSchema).min(1).max(MAX_REMINDERS),
  timeZone: z.string().min(1).max(100),
});

/** A saved reminder as `Item.payload` stores it. */
export const reminderItemPayloadSchema = z.object({
  title: z.string(),
  date: z.string(),
  time: z.string(),
  timeZone: z.string(),
  note: z.string().nullable(),
});

export type ReminderCard = z.infer<typeof reminderCardSchema>;
export type ReminderDraft = z.infer<typeof reminderDraftSchema>;
export type ReminderItemPayload = z.infer<typeof reminderItemPayloadSchema>;
