import { HttpStatus, Injectable } from '@nestjs/common';
import { IANAZone } from 'luxon';
import { z } from 'zod';
import { CalendarHandler } from '../calendar/calendar.handler';
import { AnalysisKind, AnalysisStatus } from '../generated/prisma/client';
import { ItemService } from '../items/item.service';
import { KindRegistry } from '../items/kind-registry';
import { ScanUsageService } from '../usage/scan-usage.service';
import { VocabularySelectionService } from '../vocabulary/vocabulary-selection.service';
import { AnalysisApiException } from './analysis-api.exception';
import {
  type AnalysisAgent,
  LangChainAnalysisAgent,
} from './analysis-agent.service';
import {
  type AnalysisRecord,
  AnalysisNotFoundError,
  AnalysisRepository,
} from './analysis.repository';
import {
  type AnalysisContext,
  analysisContextSchema,
  detectedKindsOf,
  switchKindSchema,
} from './analysis.schemas';
import { ImageStorageService } from './image-storage.service';
import { ImageValidatorService } from './image-validator.service';
import { KindSwitchService } from './kind-switch.service';

const idempotencyKeySchema = z.uuid();
const DRAFT_LIFETIME_MS = 24 * 60 * 60 * 1_000;

@Injectable()
export class AnalysisService {
  private readonly agent: AnalysisAgent;

  constructor(
    private readonly repository: AnalysisRepository,
    private readonly storage: ImageStorageService,
    private readonly imageValidator: ImageValidatorService,
    private readonly kinds: KindRegistry,
    private readonly items: ItemService,
    private readonly calendar: CalendarHandler,
    private readonly vocabularySelection: VocabularySelectionService,
    private readonly kindSwitch: KindSwitchService,
    private readonly usage: ScanUsageService,
    agent: LangChainAnalysisAgent,
  ) {
    this.agent = agent;
  }

  async analyze(input: {
    userId: string;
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
    const context = this.parseContext(input.context);

    const image = await this.imageValidator.validate(input.file);
    const duplicate = await this.repository.findDuplicate(
      input.userId,
      key.data,
      image.sha256,
    );
    if (duplicate && this.isExpiredUnconfirmed(duplicate)) {
      const storageKey = await this.repository.deleteDraft(
        input.userId,
        duplicate.id,
      );
      if (storageKey) await this.storage.delete(storageKey);
    } else if (duplicate) {
      return this.mapDuplicate(duplicate);
    }

    // After the duplicate check, so a repeated request costs no scan. Before
    // the file is written, so a refused scan stores nothing.
    const ticket = await this.usage.reserve(input.userId, {
      sample: context.sample === true,
    });
    let stored: Awaited<ReturnType<ImageStorageService['save']>>;
    try {
      stored = await this.storage.save(image.bytes, image.mimeType);
    } catch (error) {
      await this.usage.release(ticket, 'server_error');
      throw error;
    }
    let created: AnalysisRecord;
    try {
      const agentResult = await this.agent.analyze(
        image.bytes,
        image.mimeType,
        context,
        (extraction) =>
          this.kinds.forWire(extraction.kind)?.assertUsable?.(extraction),
      );
      const extraction = agentResult.extraction;
      if (extraction.kind === 'unsupported') {
        throw new AnalysisApiException(
          HttpStatus.UNPROCESSABLE_ENTITY,
          extraction.unsupportedReason === 'unreadable'
            ? 'UNREADABLE_SCREENSHOT'
            : 'UNSUPPORTED_SCREENSHOT',
          extraction.unsupportedMessage ??
            'Remnas found nothing to save in this screenshot.',
        );
      }

      const handler = this.kinds.forWire(extraction.kind);
      if (!handler) {
        throw new Error(`No handler is registered for ${extraction.kind}`);
      }
      const draft = handler.draftFromExtraction(extraction, context);

      const expiresAt = new Date(Date.now() + DRAFT_LIFETIME_MS);
      try {
        created = await this.repository.createAnalysis({
          userId: input.userId,
          image,
          storageKey: stored.storageKey,
          accessTokenHash: stored.accessTokenHash,
          idempotencyKey: key.data,
          kind: handler.kind,
          detectedKinds: this.storedKinds(detectedKindsOf(extraction)),
          model: agentResult.model,
          attemptCount: agentResult.attemptCount,
          draft,
          expiresAt,
          sample: ticket.type === 'sample',
        });
      } catch (error) {
        // Only the write itself can have raced: a lookup after it succeeded
        // would match the row we just inserted and delete its screenshot.
        const racedDuplicate = await this.repository.findDuplicate(
          input.userId,
          key.data,
          image.sha256,
        );
        if (!racedDuplicate) throw error;
        await this.storage.delete(stored.storageKey);
        // The other request holds the scan of this screenshot.
        await this.usage.release(ticket, 'no_result');
        return this.mapDuplicate(racedDuplicate);
      }
    } catch (error) {
      await this.storage.delete(stored.storageKey);
      const failure = this.agentFailure(error);
      await this.usage.release(ticket, this.releaseReasonOf(failure));
      throw failure;
    }

    // The stored row owns the screenshot from here on, so a failure while
    // mapping it must surface rather than delete a file the database still
    // points at.
    return this.mapAnalysis(created, false);
  }

  async reserve(userId: string, id: string, input: unknown): Promise<unknown> {
    const analysis = await this.requireAnalysis(userId, id);
    if (analysis.item) return this.items.envelopeWithFreshToken(analysis.item);
    this.assertKind(analysis, AnalysisKind.CALENDAR, {
      code: 'RESERVATION_NOT_SUPPORTED',
      message: 'Only calendar drafts are reserved.',
    });
    this.assertDraftActive(analysis);
    return this.calendar.reserve(analysis, input);
  }

  async selectTerm(
    userId: string,
    id: string,
    input: unknown,
  ): Promise<unknown> {
    const analysis = await this.requireAnalysis(userId, id);
    if (analysis.item) {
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

  /**
   * Moves the draft to the kind the user picked. The agent runs at most once
   * per kind, so this can take as long as `analyze`.
   */
  async switchKind(
    userId: string,
    id: string,
    input: unknown,
  ): Promise<unknown> {
    const body = switchKindSchema.safeParse(input);
    const target = body.success ? this.kinds.forWire(body.data.kind) : null;
    if (!body.success || !target) {
      throw new AnalysisApiException(
        HttpStatus.BAD_REQUEST,
        'INVALID_KIND',
        'Choose one of the kinds Remnas supports.',
      );
    }
    const context = this.parseContext(body.data.context);

    const analysis = await this.requireAnalysis(userId, id);
    if (analysis.item) {
      throw new AnalysisApiException(
        HttpStatus.CONFLICT,
        'ITEM_ALREADY_CONFIRMED',
        'Delete the saved item instead.',
      );
    }
    this.assertDraftActive(analysis);

    let switched: AnalysisRecord;
    try {
      switched = await this.kindSwitch.switchTo(analysis, target, context);
    } catch (error) {
      throw this.agentFailure(error);
    }
    return this.mapAnalysis(switched, false);
  }

  async finalize(userId: string, id: string, input: unknown): Promise<unknown> {
    const analysis = await this.requireAnalysis(userId, id);
    if (analysis.item) return this.items.envelopeWithFreshToken(analysis.item);
    this.assertDraftActive(analysis);

    const handler = this.kinds.forKind(analysis.kind);
    try {
      const item = await this.repository.finalizeItem({
        analysisId: analysis.id,
        kind: analysis.kind,
        ...handler.buildItem(analysis, input),
      });
      return this.items.envelopeWithFreshToken(item);
    } catch (error) {
      if (!(error instanceof AnalysisNotFoundError)) throw error;
      throw new AnalysisApiException(
        HttpStatus.NOT_FOUND,
        'ANALYSIS_NOT_FOUND',
        'Draft was not found or has expired.',
      );
    }
  }

  async cancel(userId: string, id: string): Promise<void> {
    const analysis = await this.repository.findAnalysis(userId, id);
    if (!analysis) return;
    if (analysis.status === AnalysisStatus.CONFIRMED) {
      throw new AnalysisApiException(
        HttpStatus.CONFLICT,
        'ITEM_ALREADY_CONFIRMED',
        'Delete the saved item instead.',
      );
    }
    const storageKey = await this.repository.deleteDraft(userId, id);
    if (storageKey) await this.storage.delete(storageKey);
  }

  async purgeExpiredDrafts(now = new Date()): Promise<number> {
    const expired = await this.repository.expiredDrafts(now);
    for (const analysis of expired) {
      const storageKey = await this.repository.deleteDraft(
        analysis.userId,
        analysis.id,
      );
      if (storageKey) await this.storage.delete(storageKey);
    }
    return expired.length;
  }

  private async mapDuplicate(analysis: AnalysisRecord): Promise<unknown> {
    if (analysis.item) return this.items.envelopeWithFreshToken(analysis.item);
    return this.mapAnalysis(analysis, true);
  }

  private mapAnalysis(analysis: AnalysisRecord, reused: boolean): unknown {
    const handler = this.kinds.forKind(analysis.kind);
    return {
      outcome: 'draft',
      kind: handler.wireKind,
      reused,
      analysisId: analysis.id,
      expiresAt: analysis.expiresAt.toISOString(),
      draft: handler.parseDraft(analysis.draft),
      alternativeKinds: this.kindSwitch.alternativesOf(analysis),
    };
  }

  private parseContext(input: unknown): AnalysisContext {
    const context = analysisContextSchema.safeParse(input);
    if (!context.success || !IANAZone.isValidZone(context.data.timeZone)) {
      throw new AnalysisApiException(
        HttpStatus.BAD_REQUEST,
        'INVALID_ANALYSIS_CONTEXT',
        'Analysis context must include a valid local time, IANA timezone, and locale.',
      );
    }
    return context.data;
  }

  /** The kind names of the agent, as the database stores them. */
  private storedKinds(wireKinds: string[]): AnalysisKind[] {
    return wireKinds.flatMap((wireKind) => {
      const handler = this.kinds.forWire(wireKind);
      return handler ? [handler.kind] : [];
    });
  }

  /**
   * What a failed agent call answers. An error that already has a code for
   * the client is kept as it is.
   */
  private agentFailure(error: unknown): AnalysisApiException {
    if (error instanceof AnalysisApiException) return error;
    if (error instanceof Error && error.name === 'TimeoutError') {
      return new AnalysisApiException(
        HttpStatus.GATEWAY_TIMEOUT,
        'ANALYSIS_TIMEOUT',
        'Screenshot analysis timed out. Try again.',
      );
    }
    return new AnalysisApiException(
      HttpStatus.BAD_GATEWAY,
      'ANALYSIS_UNAVAILABLE',
      'Screenshot analysis is unavailable. Try again.',
    );
  }

  /**
   * The AI answered when the failure is one of the 4xx codes of this API, for
   * example `UNSUPPORTED_SCREENSHOT`. A 5xx means the AI did not answer.
   */
  private releaseReasonOf(
    failure: AnalysisApiException,
  ): 'no_result' | 'server_error' {
    return failure.getStatus() < 500 ? 'no_result' : 'server_error';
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

  /** A draft of another user answers the same 404 as a draft that is gone. */
  private async requireAnalysis(
    userId: string,
    id: string,
  ): Promise<AnalysisRecord> {
    const analysis = await this.repository.findAnalysis(userId, id);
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
