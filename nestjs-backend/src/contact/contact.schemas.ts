import { z } from 'zod';

/** The most contacts one draft holds. */
export const MAX_CONTACTS = 5;

/** The most phones, and the most emails, of one contact. */
export const MAX_CONTACT_VALUES = 3;

/**
 * One contact. The agent returns this shape, the draft stores it, and the app
 * sends it back in `finalize` with the values the user saw and edited.
 *
 * A contact needs a name, and a phone or an email. `ContactDraftService`
 * checks that, and it checks each phone and each email.
 */
export const contactCardSchema = z.object({
  name: z.string().max(200).nullable(),
  company: z.string().max(200).nullable(),
  jobTitle: z.string().max(200).nullable(),
  phones: z.array(z.string().max(40)).max(MAX_CONTACT_VALUES),
  emails: z.array(z.string().max(254)).max(MAX_CONTACT_VALUES),
});

/** `Analysis.draft` of a contact: 1 to 5 contacts, the main one first. */
export const contactDraftSchema = z.object({
  candidates: z.array(contactCardSchema).min(1).max(MAX_CONTACTS),
});

/** A saved contact as `Item.payload` stores it. */
export const contactItemPayloadSchema = z.object({
  name: z.string(),
  company: z.string().nullable(),
  jobTitle: z.string().nullable(),
  phones: z.array(z.string()),
  emails: z.array(z.string()),
});

/**
 * At least 3 digits. Phone formats differ by country, so nothing more is
 * checked. The Android app has the same rule (`ContactCardValidation.kt`).
 */
export function isPhone(value: string): boolean {
  return (value.match(/\p{Nd}/gu) ?? []).length >= 3;
}

/** One `@` with text on both sides, and no space. The Android app has the same rule. */
export function isEmail(value: string): boolean {
  return /^[^\s@]+@[^\s@]+$/u.test(value);
}

export type ContactCard = z.infer<typeof contactCardSchema>;
export type ContactDraft = z.infer<typeof contactDraftSchema>;
export type ContactItemPayload = z.infer<typeof contactItemPayloadSchema>;
