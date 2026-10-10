import { z } from 'zod';
import { calendarExtractionSchema } from '../calendar/calendar.schemas';
import {
  MAX_DETECTED_CANDIDATES,
  vocabularyCandidateSchema,
} from '../vocabulary/vocabulary.schemas';

export const analysisKindSchema = z.enum(['calendar', 'vocabulary']);

export const analysisContextSchema = z.object({
  now: z.iso.datetime({ offset: true }),
  timeZone: z.string().min(1).max(100),
  locale: z.string().min(2).max(35),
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
  kind: z.enum(['calendar', 'vocabulary', 'unsupported']),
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
