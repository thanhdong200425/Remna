import { Injectable } from '@nestjs/common';
import type {
  AnalysisRecord,
  ItemRecord,
} from '../analysis/analysis.repository';
import type { AgentExtraction } from '../analysis/analysis.schemas';
import type { KindHandler, NewItem } from '../analysis/kind-handler';
import { AnalysisKind } from '../generated/prisma/client';
import { ContactDraftService } from './contact-draft.service';
import {
  type ContactDraft,
  contactDraftSchema,
  contactItemPayloadSchema,
} from './contact.schemas';

@Injectable()
export class ContactHandler implements KindHandler {
  readonly kind = AnalysisKind.CONTACT;
  readonly wireKind = 'contact';

  constructor(private readonly draftService: ContactDraftService) {}

  assertUsable(extraction: AgentExtraction): void {
    this.draftService.assertUsable(extraction);
  }

  draftFromExtraction(extraction: AgentExtraction): ContactDraft {
    return this.draftService.fromExtraction(extraction);
  }

  parseDraft(draft: unknown): unknown {
    return contactDraftSchema.parse(draft);
  }

  /**
   * Every value comes from the request: the user can change each field, and
   * can choose another contact of the draft. The Contacts form of the phone
   * gives no id back, so the item has no external id.
   */
  buildItem(_analysis: AnalysisRecord, input: unknown): NewItem {
    return {
      externalId: null,
      payload: contactItemPayloadSchema.parse(
        this.draftService.validateItem(input),
      ),
    };
  }

  itemFields(item: ItemRecord): Record<string, unknown> {
    return contactItemPayloadSchema.parse(item.payload);
  }
}
