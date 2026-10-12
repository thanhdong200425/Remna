import { Injectable } from '@nestjs/common';
import type {
  AnalysisRecord,
  ItemRecord,
} from '../analysis/analysis.repository';
import type { AgentExtraction } from '../analysis/analysis.schemas';
import type { KindHandler, NewItem } from '../analysis/kind-handler';
import { AnalysisKind } from '../generated/prisma/client';
import { PlaceDraftService } from './place-draft.service';
import {
  type PlaceDraft,
  placeDraftSchema,
  placeItemPayloadSchema,
} from './place.schemas';

@Injectable()
export class PlaceHandler implements KindHandler {
  readonly kind = AnalysisKind.PLACE;
  readonly wireKind = 'place';

  constructor(private readonly draftService: PlaceDraftService) {}

  assertUsable(extraction: AgentExtraction): void {
    this.draftService.assertUsable(extraction);
  }

  draftFromExtraction(extraction: AgentExtraction): PlaceDraft {
    return this.draftService.fromExtraction(extraction);
  }

  parseDraft(draft: unknown): unknown {
    return placeDraftSchema.parse(draft);
  }

  /**
   * Every value comes from the request: the user can change each field, and
   * can choose another place of the draft. Maps gives no id back, so the item
   * has no external id.
   */
  buildItem(_analysis: AnalysisRecord, input: unknown): NewItem {
    return {
      externalId: null,
      payload: placeItemPayloadSchema.parse(
        this.draftService.validateItem(input),
      ),
    };
  }

  itemFields(item: ItemRecord): Record<string, unknown> {
    return placeItemPayloadSchema.parse(item.payload);
  }
}
