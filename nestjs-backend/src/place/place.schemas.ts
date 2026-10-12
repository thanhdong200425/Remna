import { z } from 'zod';

/** The most places one draft holds. */
export const MAX_PLACES = 5;

/**
 * One place. The agent returns this shape, the draft stores it, and the app
 * sends it back in `finalize` with the values the user saw and edited.
 *
 * A place needs a name or an address. One zod object cannot say "one of
 * two", so `PlaceDraftService` checks that.
 */
export const placeCardSchema = z.object({
  name: z.string().max(200).nullable(),
  address: z.string().max(500).nullable(),
  note: z.string().max(1_000).nullable(),
});

/** `Analysis.draft` of a place: 1 to 5 places, the main one first. */
export const placeDraftSchema = z.object({
  candidates: z.array(placeCardSchema).min(1).max(MAX_PLACES),
});

/** A saved place as `Item.payload` stores it. */
export const placeItemPayloadSchema = z.object({
  name: z.string().nullable(),
  address: z.string().nullable(),
  note: z.string().nullable(),
});

export type PlaceCard = z.infer<typeof placeCardSchema>;
export type PlaceDraft = z.infer<typeof placeDraftSchema>;
