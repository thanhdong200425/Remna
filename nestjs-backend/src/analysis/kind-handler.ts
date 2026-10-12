import type { AnalysisKind, Prisma } from '../generated/prisma/client';
import type { AnalysisRecord, ItemRecord } from './analysis.repository';
import type {
  AgentExtraction,
  AnalysisContext,
  WIRE_KINDS,
} from './analysis.schemas';

/** The kind names the API and the agent use. */
export type WireKind = (typeof WIRE_KINDS)[number];

/** What a kind hands back for the shared write in `AnalysisRepository.finalizeItem`. */
export type NewItem = {
  payload: Prisma.InputJsonObject;
  externalId: string | null;
};

/**
 * Everything that differs between kinds once a screenshot is analyzed. The
 * shared lifecycle (store, list, read, delete) lives in `AnalysisService` and
 * `ItemService`; a new kind is one implementation of this plus one entry in
 * `ItemsModule`.
 *
 * Steps only one kind has, such as the calendar reservation and the vocabulary
 * typed-word fallback, stay outside this interface.
 */
export interface KindHandler {
  readonly kind: AnalysisKind;
  readonly wireKind: WireKind;

  /**
   * Runs inside the agent retry loop. Throwing `InvalidAgentOutputError` spends
   * another attempt.
   */
  assertUsable?(extraction: AgentExtraction): void;

  draftFromExtraction(
    extraction: AgentExtraction,
    context: AnalysisContext,
  ): Prisma.InputJsonObject;

  parseDraft(draft: unknown): unknown;

  /** Validates the confirm request against the stored analysis. Does not write. */
  buildItem(analysis: AnalysisRecord, input: unknown): NewItem;

  /** Parses the stored payload and returns the item fields of the API response. */
  itemFields(item: ItemRecord): Record<string, unknown>;
}

export const KIND_HANDLERS = Symbol('KIND_HANDLERS');
