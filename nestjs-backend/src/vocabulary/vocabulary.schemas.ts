import { z } from 'zod';
import { appLanguageSchema } from '../common/language';

export const MAX_DETECTED_CANDIDATES = 4;
export const MAX_STORED_CANDIDATES = 8;

export const vocabularyFields = [
  'term',
  'definition',
  'partOfSpeech',
  'pronunciation',
  'example',
] as const;

export const vocabularyFieldSchema = z.enum(vocabularyFields);

export const candidateOriginSchema = z.enum(['detected', 'typed']);

/** One candidate exactly as the agent returns it. Every card is complete. */
export const vocabularyCandidateSchema = z.object({
  term: z.string().min(1).max(200),
  surfaceForm: z.string().min(1).max(200),
  definition: z.string().min(1).max(1_000),
  partOfSpeech: z.string().max(50).nullable(),
  pronunciation: z.string().max(100).nullable(),
  example: z.string().max(1_000).nullable(),
});

/** A candidate persisted in the draft. `origin` is stamped by the server. */
export const storedCandidateSchema = vocabularyCandidateSchema.extend({
  origin: candidateOriginSchema,
});

export const vocabularyDraftSchema = z.object({
  sourceSentence: z.string().max(1_000).nullable(),
  candidates: z.array(storedCandidateSchema).min(1).max(MAX_STORED_CANDIDATES),
  selectedTerm: z.string().max(200).nullable(),
});

/** The reviewed card the client sends to finalize. Untrusted input. */
export const vocabularyItemInputSchema = z.object({
  term: z.string().max(200).nullable(),
  definition: z.string().max(1_000).nullable(),
  partOfSpeech: z.string().max(50).nullable(),
  pronunciation: z.string().max(100).nullable(),
  example: z.string().max(1_000).nullable(),
});

export const selectTermSchema = z.object({
  term: z.string().min(1).max(200),
  /** The language of the definition. Missing means English. */
  language: appLanguageSchema,
});

/** Output of the second, text-only agent call behind the typed-word fallback. */
export const termDefinitionSchema = z.object({
  found: z.boolean(),
  term: z.string().max(200).nullable(),
  surfaceForm: z.string().max(200).nullable(),
  definition: z.string().max(1_000).nullable(),
  partOfSpeech: z.string().max(50).nullable(),
  pronunciation: z.string().max(100).nullable(),
  example: z.string().max(1_000).nullable(),
});

/** A confirmed vocabulary item as `Item.payload` stores it. */
export const vocabularyItemPayloadSchema = z.object({
  term: z.string(),
  definition: z.string(),
  partOfSpeech: z.string().nullable(),
  pronunciation: z.string().nullable(),
  example: z.string().nullable(),
  sourceSentence: z.string().nullable(),
});

/**
 * The body of `PUT /items/:id/anki-note`. `noteId` is the id AnkiDroid gave
 * the note: a positive 64-bit number, sent as text. Untrusted input.
 */
export const ankiNoteLinkSchema = z.object({
  noteId: z.string().regex(/^[1-9][0-9]{0,18}$/),
});

export type VocabularyField = z.infer<typeof vocabularyFieldSchema>;
export type VocabularyCandidate = z.infer<typeof vocabularyCandidateSchema>;
export type StoredCandidate = z.infer<typeof storedCandidateSchema>;
export type VocabularyDraft = z.infer<typeof vocabularyDraftSchema>;
export type VocabularyItemInput = z.infer<typeof vocabularyItemInputSchema>;
export type TermDefinition = z.infer<typeof termDefinitionSchema>;
