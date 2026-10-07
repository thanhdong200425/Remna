import { HttpStatus, Injectable } from '@nestjs/common';
import { IANAZone } from 'luxon';
import { z } from 'zod';
import { CalendarDraftService } from '../calendar/calendar-draft.service';
import { CalendarItemService } from '../calendar/calendar-item.service';
import { AnalysisKind, AnalysisStatus } from '../generated/prisma/client';
import { VocabularyDraftService } from '../vocabulary/vocabulary-draft.service';
import { VocabularyItemService } from '../vocabulary/vocabulary-item.service';
import { VocabularySelectionService } from '../vocabulary/vocabulary-selection.service';
import { AnalysisApiException } from './analysis-api.exception';
import {
  ANALYSIS_MODEL,
  type AnalysisAgent,
  LangChainAnalysisAgent,
} from './analysis-agent.service';
import {
  type AnalysisItem,
  type AnalysisRecord,
  AnalysisRepository,
} from './analysis.repository';
import { analysisContextSchema } from './analysis.schemas';
import { ImageStorageService } from './image-storage.service';
import { ImageValidatorService } from './image-validator.service';

const idempotencyKeySchema = z.uuid();
const DRAFT_LIFETIME_MS = 24 * 60 * 60 * 1_000;

@Injectable()
export class AnalysisService {
  private readonly agent: AnalysisAgent;

  constructor(
    private readonly repository: AnalysisRepository,
    private readonly storage: ImageStorageService,
    private readonly imageValidator: ImageValidatorService,
    private readonly calendarDrafts: CalendarDraftService,
    private readonly calendarItems: CalendarItemService,
    private readonly vocabularyDrafts: VocabularyDraftService,
    private readonly vocabularyItems: VocabularyItemService,
    private readonly vocabularySelection: VocabularySelectionService,
    agent: LangChainAnalysisAgent,
  ) {
    this.agent = agent;
  }

  async analyze(input: {
    file: { buffer?: Buffer; mimetype?: string; size?: number };
    idempotencyKey: string | undefined;
    context: unknown;
  }): Promise<unknown> {
    const key = idempotencyKeySchema.safeParse(input.idempotencyKey);
    if (!key.success) {
      throw new AnalysisApiException(
        HttpStatus.BAD_REQUEST,
        'INVALID_IDEMPOTENCY_KEY',
        'Idempotency-Key must be a UUID.',
      );
    }
    const context = analysisContextSchema.safeParse(input.context);
    if (!context.success || !IANAZone.isValidZone(context.data.timeZone)) {
      throw new AnalysisApiException(
        HttpStatus.BAD_REQUEST,
        'INVALID_ANALYSIS_CONTEXT',
        'Analysis context must include a valid local time, IANA timezone, and locale.',
      );
    }

    const image = await this.imageValidator.validate(input.file);
    const duplicate = await this.repository.findDuplicate(
      key.data,
      image.sha256,
    );
    if (duplicate && this.isExpiredUnconfirmed(duplicate)) {
      const storageKey = await this.repository.deleteDraft(duplicate.id);
      if (storageKey) await this.storage.delete(storageKey);
    } else if (duplicate) {
      return this.mapDuplicate(duplicate);
    }

    const stored = await this.storage.save(image.bytes, image.mimeType);
    let created: AnalysisRecord;
    try {
      const agentResult = await this.agent.analyze(
        image.bytes,
        image.mimeType,
        context.data,
        (extraction) => {
          if (extraction.kind === 'vocabulary') {
            this.vocabularyDrafts.assertSelectable(extraction);
          }
        },
      );
      const extraction = agentResult.extraction;
      if (extraction.kind === 'unsupported') {
        throw new AnalysisApiException(
          HttpStatus.UNPROCESSABLE_ENTITY,
          extraction.unsupportedReason === 'unreadable'
            ? 'UNREADABLE_SCREENSHOT'
            : 'UNSUPPORTED_SCREENSHOT',
          extraction.unsupportedMessage ??
            'Remnas can only create calendar events and vocabulary items in this first version.',
        );
      }

      const kind =
        extraction.kind === 'calendar'
          ? AnalysisKind.CALENDAR
          : AnalysisKind.VOCABULARY;
      const draft =
        extraction.kind === 'calendar'
          ? this.calendarDrafts.fromExtraction(extraction, context.data)
          : this.vocabularyDrafts.fromExtraction(extraction);

      const expiresAt = new Date(Date.now() + DRAFT_LIFETIME_MS);
      try {
        created = await this.repository.createAnalysis({
          image,
          storageKey: stored.storageKey,
          accessTokenHash: stored.accessTokenHash,
          idempotencyKey: key.data,
          kind,
          model: ANALYSIS_MODEL,
          attemptCount: agentResult.attemptCount,
          draft,
          expiresAt,
        });
      } catch (error) {
        // Only the write itself can have raced: a lookup after it succeeded
        // would match the row we just inserted and delete its screenshot.
        const racedDuplicate = await this.repository.findDuplicate(
          key.data,
          image.sha256,
        );
        if (!racedDuplicate) throw error;
        await this.storage.delete(stored.storageKey);
        return this.mapDuplicate(racedDuplicate);
      }
    } catch (error) {
      await this.storage.delete(stored.storageKey);
      if (error instanceof AnalysisApiException) throw error;
      if (error instanceof Error && error.name === 'TimeoutError') {
        throw new AnalysisApiException(
          HttpStatus.GATEWAY_TIMEOUT,
          'ANALYSIS_TIMEOUT',
          'Screenshot analysis timed out. Try again.',
        );
      }
      throw new AnalysisApiException(
        HttpStatus.BAD_GATEWAY,
        'ANALYSIS_UNAVAILABLE',
        'Screenshot analysis is unavailable. Try again.',
      );
    }

    // The stored row owns the screenshot from here on, so a failure while
    // mapping it must surface rather than delete a file the database still
    // points at.
    return this.mapAnalysis(created, false);
  }

  async reserve(id: string, input: unknown): Promise<unknown> {
    const analysis = await this.requireAnalysis(id);
    const item = this.repository.itemOf(analysis);
    if (item) return this.mapItem(item);
    this.assertKind(analysis, AnalysisKind.CALENDAR, {
      code: 'RESERVATION_NOT_SUPPORTED',
      message: 'Vocabulary drafts are confirmed directly.',
    });
    this.assertDraftActive(analysis);
    return this.calendarItems.reserve(analysis, input);
  }

  async selectTerm(id: string, input: unknown): Promise<unknown> {
    const analysis = await this.requireAnalysis(id);
    if (this.repository.itemOf(analysis)) {
      throw new AnalysisApiException(
        HttpStatus.CONFLICT,
        'ITEM_ALREADY_CONFIRMED',
        'Delete the saved item instead.',
      );
    }
    this.assertKind(analysis, AnalysisKind.VOCABULARY, {
      code: 'SELECTION_NOT_SUPPORTED',
      message: 'Only vocabulary drafts support word selection.',
    });
    this.assertDraftActive(analysis);
    return this.vocabularySelection.selectTerm(analysis, input);
  }

  async finalize(id: string, input: unknown): Promise<unknown> {
    const analysis = await this.requireAnalysis(id);
    const item = this.repository.itemOf(analysis);
    if (item) return this.mapItem(item);
    this.assertDraftActive(analysis);

    return analysis.kind === AnalysisKind.CALENDAR
      ? this.calendarItems.finalize(analysis, input)
      : this.vocabularyItems.finalize(analysis, input);
  }

  async cancel(id: string): Promise<void> {
    const analysis = await this.repository.findAnalysis(id);
    if (!analysis) return;
    if (analysis.status === AnalysisStatus.CONFIRMED) {
      throw new AnalysisApiException(
        HttpStatus.CONFLICT,
        'ITEM_ALREADY_CONFIRMED',
        'Delete the saved item instead.',
      );
    }
    const storageKey = await this.repository.deleteDraft(id);
    if (storageKey) await this.storage.delete(storageKey);
  }

  async purgeExpiredDrafts(now = new Date()): Promise<number> {
    const expired = await this.repository.expiredDrafts(now);
    for (const analysis of expired) {
      const storageKey = await this.repository.deleteDraft(analysis.id);
      if (storageKey) await this.storage.delete(storageKey);
    }
    return expired.length;
  }

  private async mapDuplicate(analysis: AnalysisRecord): Promise<unknown> {
    const item = this.repository.itemOf(analysis);
    if (item) return this.mapItem(item);
    return this.mapAnalysis(analysis, true);
  }

  private mapItem(item: AnalysisItem): Promise<unknown> {
    return item.kind === 'calendar'
      ? this.calendarItems.mapWithFreshToken(item.record)
      : this.vocabularyItems.mapWithFreshToken(item.record);
  }

  private mapAnalysis(analysis: AnalysisRecord, reused: boolean): unknown {
    const calendar = analysis.kind === AnalysisKind.CALENDAR;
    return {
      outcome: 'draft',
      kind: calendar ? 'calendar' : 'vocabulary',
      reused,
      analysisId: analysis.id,
      expiresAt: analysis.expiresAt.toISOString(),
      draft: calendar
        ? this.calendarItems.parseDraft(analysis.draft)
        : this.vocabularyItems.parseDraft(analysis.draft),
    };
  }

  private assertKind(
    analysis: AnalysisRecord,
    expected: AnalysisKind,
    error: { code: string; message: string },
  ): void {
    if (analysis.kind !== expected) {
      throw new AnalysisApiException(
        HttpStatus.CONFLICT,
        error.code,
        error.message,
      );
    }
  }

  private assertDraftActive(analysis: AnalysisRecord): void {
    if (this.isExpiredUnconfirmed(analysis)) {
      throw new AnalysisApiException(
        HttpStatus.NOT_FOUND,
        'ANALYSIS_NOT_FOUND',
        'Draft was not found or has expired.',
      );
    }
  }

  private isExpiredUnconfirmed(analysis: AnalysisRecord): boolean {
    return (
      analysis.status !== AnalysisStatus.CONFIRMED &&
      analysis.expiresAt.getTime() <= Date.now()
    );
  }

  private async requireAnalysis(id: string): Promise<AnalysisRecord> {
    const analysis = await this.repository.findAnalysis(id);
    if (!analysis) {
      throw new AnalysisApiException(
        HttpStatus.NOT_FOUND,
        'ANALYSIS_NOT_FOUND',
        'Draft was not found or has expired.',
      );
    }
    return analysis;
  }
}
