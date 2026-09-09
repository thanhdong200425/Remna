import { HttpStatus, Injectable } from '@nestjs/common';
import { AnalysisApiException } from '../analysis/analysis-api.exception';
import {
  type AnalysisRecord,
  AnalysisRepository,
  type VocabularyItemRecord,
} from '../analysis/analysis.repository';
import { ScreenshotAccessService } from '../analysis/screenshot-access.service';
import { VocabularyDraftService } from './vocabulary-draft.service';
import { vocabularyDraftSchema } from './vocabulary.schemas';

@Injectable()
export class VocabularyItemService {
  constructor(
    private readonly repository: AnalysisRepository,
    private readonly draftService: VocabularyDraftService,
    private readonly screenshots: ScreenshotAccessService,
  ) {}

  parseDraft(draft: unknown): unknown {
    return vocabularyDraftSchema.parse(draft);
  }

  async finalize(analysis: AnalysisRecord, input: unknown): Promise<unknown> {
    const values = this.draftService.validateItem(input);
    const draft = vocabularyDraftSchema.parse(analysis.draft);
    const item = await this.repository.finalizeVocabulary({
      analysisId: analysis.id,
      term: values.term,
      definition: values.definition,
      partOfSpeech: values.partOfSpeech,
      pronunciation: values.pronunciation,
      example: values.example,
      sourceSentence: draft.sourceSentence,
    });
    return this.mapWithFreshToken(item);
  }

  async listItems(): Promise<unknown[]> {
    const items = await this.repository.listVocabularyItems();
    return items.map((item) => this.mapExisting(item));
  }

  async getItem(id: string): Promise<unknown> {
    return this.mapWithFreshToken(await this.requireItem(id));
  }

  async getScreenshot(
    id: string,
    token: string | undefined,
  ): Promise<{ bytes: Buffer; mimeType: string }> {
    const item = await this.requireItem(id);
    return this.screenshots.read(item.screenshot, token);
  }

  async deleteItem(id: string): Promise<string | null> {
    return this.repository.deleteVocabularyItem(id);
  }

  async mapWithFreshToken(item: VocabularyItemRecord): Promise<unknown> {
    const access = await this.screenshots.issue(
      item.screenshotId,
      `/api/vocabulary-items/${item.id}/screenshot`,
    );
    return this.mapExisting(item, access);
  }

  mapExisting(
    item: VocabularyItemRecord,
    screenshot?: { url: string; accessToken: string },
  ): unknown {
    return {
      outcome: 'existing_item',
      kind: 'vocabulary',
      reused: true,
      item: {
        id: item.id,
        term: item.term,
        definition: item.definition,
        partOfSpeech: item.partOfSpeech,
        pronunciation: item.pronunciation,
        example: item.example,
        sourceSentence: item.sourceSentence,
        createdAt: item.createdAt.toISOString(),
        screenshot,
      },
    };
  }

  private async requireItem(id: string): Promise<VocabularyItemRecord> {
    const item = await this.repository.findVocabularyItem(id);
    if (!item) {
      throw new AnalysisApiException(
        HttpStatus.NOT_FOUND,
        'VOCABULARY_ITEM_NOT_FOUND',
        'Vocabulary item was not found.',
      );
    }
    return item;
  }
}
