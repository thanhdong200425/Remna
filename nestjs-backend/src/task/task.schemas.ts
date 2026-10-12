import { z } from 'zod';
import { localDateSchema, localTimeSchema } from '../analysis/local-date-time';

/** The most tasks one draft holds. */
export const MAX_TASKS = 5;

/**
 * One task. The agent returns this shape, the draft stores it, and the app
 * sends it back in `finalize` with the values the user saw and edited.
 *
 * A task needs a title, and a due time needs a due date. `TaskDraftService`
 * checks both.
 */
export const taskCardSchema = z.object({
  title: z.string().max(200).nullable(),
  dueDate: localDateSchema,
  dueTime: localTimeSchema,
  note: z.string().max(1_000).nullable(),
});

/**
 * `Analysis.draft` of a task: 1 to 5 tasks, the main one first, and the time
 * zone of the phone at the analysis. The due date and time are wall-clock
 * values in that zone.
 */
export const taskDraftSchema = z.object({
  candidates: z.array(taskCardSchema).min(1).max(MAX_TASKS),
  timeZone: z.string().min(1).max(100),
});

/** A saved task as `Item.payload` stores it. */
export const taskItemPayloadSchema = z.object({
  title: z.string(),
  dueDate: z.string().nullable(),
  dueTime: z.string().nullable(),
  timeZone: z.string(),
  note: z.string().nullable(),
});

export type TaskCard = z.infer<typeof taskCardSchema>;
export type TaskDraft = z.infer<typeof taskDraftSchema>;
export type TaskItemPayload = z.infer<typeof taskItemPayloadSchema>;
