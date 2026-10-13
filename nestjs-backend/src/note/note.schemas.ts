import { z } from 'zod';

/** The most links one note holds. */
export const MAX_NOTE_LINKS = 5;

export const NOTE_TITLE_LIMIT = 200;

/** The longest text of a note. `NoteDraftService` cuts a longer text of the agent here. */
export const NOTE_TEXT_LIMIT = 4_000;

/** The longest link, counted with its scheme. */
export const NOTE_LINK_LIMIT = 2_000;

/**
 * The note fields of the flat agent output. `notes` is a calendar field, so
 * these names have a prefix.
 *
 * The limits are wider than the ones of a note. An agent value over a zod
 * limit fails the whole analysis, and a screenshot can hold more text than a
 * note keeps. `NoteDraftService` cuts the values down.
 */
export const noteExtractionShape = {
  noteTitle: z.string().max(500).nullable(),
  noteText: z.string().max(12_000).nullable(),
  noteLinks: z.array(z.string().max(4_000)).max(20),
};

/**
 * One note. The draft stores this shape, and the app sends it back in
 * `finalize` with the values the user saw and edited. A screenshot gives one
 * note, so a note draft has no list of candidates.
 *
 * A note needs a text or a link. One zod object cannot say "one of two", so
 * `NoteDraftService` checks that.
 */
export const noteCardSchema = z.object({
  title: z.string().max(NOTE_TITLE_LIMIT).nullable(),
  text: z.string().max(NOTE_TEXT_LIMIT).nullable(),
  links: z.array(z.string().max(NOTE_LINK_LIMIT)).max(MAX_NOTE_LINKS),
});

/** A saved note as `Item.payload` stores it. Every link has its scheme. */
export const noteItemPayloadSchema = z.object({
  title: z.string().nullable(),
  text: z.string().nullable(),
  links: z.array(z.string()),
});

const SCHEME = /^https?:\/\//i;
const LINK =
  /^(https?:\/\/)?([\p{L}\p{N}-]+\.)+[\p{L}\p{N}-]{2,}(:\d{1,5})?([/?#].*)?$/iu;
const SPACE_OR_CONTROL = /[\s\p{Cc}]/u;

/**
 * A web link: `http://`, `https://` or no scheme, then a host with a dot, then
 * anything with no space. The Android app has the same rule
 * (`NoteValidation.kt`).
 *
 * The app opens a saved link in the browser, and the text comes from a
 * screenshot that another person may have written. So every other scheme
 * (`javascript:`, `intent:`, `file:`) is refused, and so is the `user@host`
 * form, which shows one host and opens another.
 */
export function isLink(value: string): boolean {
  return (
    withScheme(value).length <= NOTE_LINK_LIMIT &&
    !SPACE_OR_CONTROL.test(value) &&
    LINK.test(value)
  );
}

/** The link as it is stored. A link with no scheme gets `https://`. */
export function withScheme(link: string): string {
  return SCHEME.test(link) ? link : `https://${link}`;
}

export type NoteCard = z.infer<typeof noteCardSchema>;
export type NoteItemPayload = z.infer<typeof noteItemPayloadSchema>;
