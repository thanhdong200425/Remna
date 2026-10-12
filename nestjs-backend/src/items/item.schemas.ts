import { z } from 'zod';

/** The body of `PUT /items/:id/calendar-event`: the id of an Android calendar event. */
export const calendarEventLinkSchema = z.object({
  eventId: z.string().regex(/^[1-9][0-9]{0,18}$/),
});
