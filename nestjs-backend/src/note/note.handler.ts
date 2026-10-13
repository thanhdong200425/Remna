import { Injectable } from '@nestjs/common';
import type {
  AnalysisRecord,
  ItemRecord,
} from '../analysis/analysis.repository';
import type { AgentExtraction } from '../analysis/analysis.schemas';
import type { KindHandler, NewItem } from '../analysis/kind-handler';
import { AnalysisKind } from '../generated/prisma/client';
import { NoteDraftService } from './note-draft.service';
import {
  type NoteCard,
  noteCardSchema,
  noteItemPayloadSchema,
} from './note.schemas';

@Injectable()
export class NoteHandler implements KindHandler {
  readonly kind = AnalysisKind.NOTE;
  readonly wireKind = 'note';

  constructor(private readonly draftService: NoteDraftService) {}

  assertUsable(extraction: AgentExtraction): void {
    this.draftService.assertUsable(extraction);
  }

  draftFromExtraction(extraction: AgentExtraction): NoteCard {
    return this.draftService.fromExtraction(extraction);
  }

  parseDraft(draft: unknown): unknown {
    return noteCardSchema.parse(draft);
  }

  /**
   * Every value comes from the request: the user can change each field. A
   * notes app gives no id back, so the item has no external id.
   */
  buildItem(_analysis: AnalysisRecord, input: unknown): NewItem {
    return {
      externalId: null,
      payload: noteItemPayloadSchema.parse(
        this.draftService.validateItem(input),
      ),
    };
  }

  itemFields(item: ItemRecord): Record<string, unknown> {
    return noteItemPayloadSchema.parse(item.payload);
  }
}
