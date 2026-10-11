import { Injectable } from '@nestjs/common';
import type {
  AnalysisRecord,
  ItemRecord,
} from '../analysis/analysis.repository';
import type { AgentExtraction } from '../analysis/analysis.schemas';
import type { KindHandler, NewItem } from '../analysis/kind-handler';
import { AnalysisKind } from '../generated/prisma/client';
import { VocabularyDraftService } from './vocabulary-draft.service';
import {
  type VocabularyDraft,
  vocabularyDraftSchema,
  vocabularyItemPayloadSchema,
} from './vocabulary.schemas';

@Injectable()
export class VocabularyHandler implements KindHandler {
  readonly kind = AnalysisKind.VOCABULARY;
  readonly wireKind = 'vocabulary';

  constructor(private readonly draftService: VocabularyDraftService) {}

  assertUsable(extraction: AgentExtraction): void {
    this.draftService.assertSelectable(extraction);
  }

  draftFromExtraction(extraction: AgentExtraction): VocabularyDraft {
    return this.draftService.fromExtraction(extraction);
  }

  parseDraft(draft: unknown): unknown {
    return vocabularyDraftSchema.parse(draft);
  }

  /** The card comes from the request; `sourceSentence` comes from the stored draft. */
  buildItem(analysis: AnalysisRecord, input: unknown): NewItem {
    const values = this.draftService.validateItem(input);
    const draft = vocabularyDraftSchema.parse(analysis.draft);
    return {
      externalId: null,
      payload: vocabularyItemPayloadSchema.parse({
        term: values.term,
        definition: values.definition,
        partOfSpeech: values.partOfSpeech,
        pronunciation: values.pronunciation,
        example: values.example,
        sourceSentence: draft.sourceSentence,
      }),
    };
  }

  /** `ankiNoteId` is `Item.externalId`: null until the app sent the word to Anki. */
  itemFields(item: ItemRecord): Record<string, unknown> {
    return {
      ...vocabularyItemPayloadSchema.parse(item.payload),
      ankiNoteId: item.externalId,
    };
  }
}
