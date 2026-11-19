import { z } from 'zod';
import { appLanguageSchema } from '../common/language';
import {
  calendarExtractionSchema,
  calendarFields,
} from '../calendar/calendar.schemas';
import { MAX_CONTACTS, contactCardSchema } from '../contact/contact.schemas';
import { noteExtractionShape } from '../note/note.schemas';
import { MAX_PLACES, placeCardSchema } from '../place/place.schemas';
import {
  MAX_REMINDERS,
  reminderCardSchema,
} from '../reminder/reminder.schemas';
import { MAX_TASKS, taskCardSchema } from '../task/task.schemas';
import {
  MAX_DETECTED_CANDIDATES,
  vocabularyCandidateSchema,
} from '../vocabulary/vocabulary.schemas';

/**
 * The kind names the API and the agent use. This is the one list: the agent
 * output and `WireKind` are made from it.
 */
export const WIRE_KINDS = [
  'calendar',
  'vocabulary',
  'place',
  'contact',
  'task',
  'reminder',
  'note',
] as const;

export const analysisKindSchema = z.enum(WIRE_KINDS);

export const analysisContextSchema = z.object({
  now: z.iso.datetime({ offset: true }),
  timeZone: z.string().min(1).max(100),
  locale: z.string().min(2).max(35),
  /** The language the AI writes its own text in. Missing means English. */
  language: appLanguageSchema,
  /** The app sets this for an onboarding sample. See `SAMPLE_SCAN_LIMIT`. */
  sample: z.boolean().optional(),
});

/**
 * One flat object, every per-kind field nullable or empty.
 *
 * This shape is load-bearing, not stylistic. `@langchain/google` converts this
 * schema with `toJsonSchema()` and sends it as Gemini's `responseJsonSchema`,
 * whose supported-keyword list does not include `const`. A `z.discriminatedUnion`
 * would carry its discriminator entirely on `oneOf` + `const` and silently break
 * structured output. `analysis.schemas.spec.ts` guards this.
 */
export const agentExtractionSchema = z.object({
  kind: z.enum([...WIRE_KINDS, 'unsupported']),
  /**
   * Other supported kinds in the same screenshot. The agent can repeat the
   * chosen kind here, so read this through `detectedKindsOf`.
   */
  alternativeKinds: z
    .array(analysisKindSchema)
    .max(analysisKindSchema.options.length),
  unsupportedReason: z.enum(['not_supported', 'unreadable']).nullable(),
  unsupportedMessage: z.string().max(300).nullable(),

  ...calendarExtractionSchema.shape,

  sourceSentence: z.string().max(1_000).nullable(),
  candidates: z.array(vocabularyCandidateSchema).max(MAX_DETECTED_CANDIDATES),

  // A list per kind, so no name here is the same as a calendar field above.
  places: z.array(placeCardSchema).max(MAX_PLACES),
  contacts: z.array(contactCardSchema).max(MAX_CONTACTS),
  tasks: z.array(taskCardSchema).max(MAX_TASKS),
  reminders: z.array(reminderCardSchema).max(MAX_REMINDERS),

  // One note per screenshot, so these are plain fields and not a list.
  ...noteExtractionShape,
});

/** The body of `POST /analyses/:id/kind`. `context` is checked like in `POST /analyses`. */
export const switchKindSchema = z.object({
  kind: analysisKindSchema,
  context: z.unknown(),
});

export type AnalysisKind = z.infer<typeof analysisKindSchema>;
export type AnalysisContext = z.infer<typeof analysisContextSchema>;
export type AgentExtraction = z.infer<typeof agentExtractionSchema>;

/**
 * Every kind the agent saw: the chosen kind first, then the alternatives, and
 * no kind twice. Empty for an unsupported screenshot.
 */
export function detectedKindsOf(extraction: AgentExtraction): AnalysisKind[] {
  if (extraction.kind === 'unsupported') return [];
  return [...new Set([extraction.kind, ...extraction.alternativeKinds])];
}

/**
 * Removes names that are not calendar fields from `needsReviewFields`, before
 * validation. Claude's tool input is not limited to the enum while the model
 * writes it, and on a switch to another kind it can name a field of that kind
 * (seen in the eval). Only calendar drafts read this list, so such a name has
 * no use, and without this step the whole answer fails validation.
 */
export function dropUnknownReviewFields(raw: unknown): unknown {
  if (typeof raw !== 'object' || raw === null) return raw;
  const fields = (raw as { needsReviewFields?: unknown }).needsReviewFields;
  if (!Array.isArray(fields)) return raw;
  const known = new Set<unknown>(calendarFields);
  return {
    ...raw,
    needsReviewFields: fields.filter((field) => known.has(field)),
  };
}
