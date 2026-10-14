import { z } from 'zod';

export const FEEDBACK_MAX_LENGTH = 2_000;

/** `POST /feedback`. The two versions help to find a problem again. */
export const feedbackSchema = z.object({
  message: z
    .string({ error: 'Write a message.' })
    .trim()
    .min(1, { error: 'Write a message.' })
    .max(FEEDBACK_MAX_LENGTH, {
      error: `Use ${FEEDBACK_MAX_LENGTH} characters or less.`,
    }),
  appVersion: z.string().trim().min(1).max(50).nullish(),
  osVersion: z.string().trim().min(1).max(50).nullish(),
});
