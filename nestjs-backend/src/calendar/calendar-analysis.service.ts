import { HttpStatus, Injectable } from '@nestjs/common';
import { IANAZone } from 'luxon';
import { z } from 'zod';
import { CalendarAnalysisStatus } from '../generated/prisma/client';
import { CalendarApiException } from './calendar-api.exception';
import {
  CALENDAR_MODEL,
  type CalendarAgent,
  LangChainCalendarAgent,
} from './calendar-agent.service';
import { CalendarDraftService } from './calendar-draft.service';
import {
  type AnalysisRecord,
  type CalendarItemRecord,
  CalendarRepository,
} from './calendar.repository';
import {
  analysisContextSchema,
  calendarDraftSchema,
  finalizeCalendarItemSchema,
  reservationDraftSchema,
} from './calendar.schemas';
import { ImageStorageService } from './image-storage.service';
import { ImageValidatorService } from './image-validator.service';

const idempotencyKeySchema = z.uuid();
const DRAFT_LIFETIME_MS = 24 * 60 * 60 * 1_000;

@Injectable()
export class CalendarAnalysisService {
  private readonly agent: CalendarAgent;

  constructor(
    private readonly repository: CalendarRepository,
    private readonly storage: ImageStorageService,
    private readonly imageValidator: ImageValidatorService,
    private readonly draftService: CalendarDraftService,
    agent: LangChainCalendarAgent,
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
      throw new CalendarApiException(
        HttpStatus.BAD_REQUEST,
        'INVALID_IDEMPOTENCY_KEY',
        'Idempotency-Key must be a UUID.',
      );
    }
    const context = analysisContextSchema.safeParse(input.context);
    if (!context.success || !IANAZone.isValidZone(context.data.timeZone)) {
      throw new CalendarApiException(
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
    try {
      const agentResult = await this.agent.analyze(
        image.bytes,
        image.mimeType,
        context.data,
      );
      if (agentResult.extraction.kind === 'unsupported') {
        await this.storage.delete(stored.storageKey);
        throw new CalendarApiException(
          HttpStatus.UNPROCESSABLE_ENTITY,
          agentResult.extraction.unsupportedReason === 'unreadable'
            ? 'UNREADABLE_SCREENSHOT'
            : 'UNSUPPORTED_SCREENSHOT',
          agentResult.extraction.unsupportedMessage ??
            'Remna can only create calendar events from this first version.',
        );
      }

      const draft = this.draftService.fromExtraction(
        agentResult.extraction,
        context.data,
      );
      const expiresAt = new Date(Date.now() + DRAFT_LIFETIME_MS);
      try {
        const analysis = await this.repository.createAnalysis({
          image,
          storageKey: stored.storageKey,
          accessTokenHash: stored.accessTokenHash,
          idempotencyKey: key.data,
          model: CALENDAR_MODEL,
          attemptCount: agentResult.attemptCount,
          draft,
          expiresAt,
        });
        return this.mapAnalysis(analysis, false);
      } catch (error) {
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
      if (error instanceof CalendarApiException) throw error;
      if (error instanceof Error && error.name === 'TimeoutError') {
        throw new CalendarApiException(
          HttpStatus.GATEWAY_TIMEOUT,
          'ANALYSIS_TIMEOUT',
          'Calendar analysis timed out. Try again.',
        );
      }
      throw new CalendarApiException(
        HttpStatus.BAD_GATEWAY,
        'ANALYSIS_UNAVAILABLE',
        'Calendar analysis is unavailable. Try again.',
      );
    }
  }

  async reserve(id: string, input: unknown): Promise<unknown> {
    const analysis = await this.requireAnalysis(id);
    if (analysis.status === CalendarAnalysisStatus.CONFIRMED) {
      return this.mapItemWithFreshToken(analysis.calendarItem!);
    }
    this.assertDraftActive(analysis);
    const values = this.draftService.validateReservation(input);
    const reserved = await this.repository.reserve(id, values.draft);
    return {
      analysisId: reserved.id,
      status: 'reserved',
      draft: values.draft,
      startAt: values.startAt.toISOString(),
      endAt: values.endAt.toISOString(),
    };
  }

  async finalize(id: string, input: unknown): Promise<unknown> {
    const body = finalizeCalendarItemSchema.safeParse(input);
    if (!body.success) {
      throw new CalendarApiException(
        HttpStatus.BAD_REQUEST,
        'INVALID_ANDROID_EVENT',
        'Android calendar and event IDs are required.',
      );
    }
    const analysis = await this.requireAnalysis(id);
    if (analysis.calendarItem) {
      return this.mapItemWithFreshToken(analysis.calendarItem);
    }
    this.assertDraftActive(analysis);
    if (
      analysis.status !== CalendarAnalysisStatus.RESERVED ||
      !analysis.reservedDraft
    ) {
      throw new CalendarApiException(
        HttpStatus.CONFLICT,
        'DRAFT_NOT_RESERVED',
        'Reserve the edited draft before creating the Android event.',
      );
    }
    const reserved = reservationDraftSchema.parse(analysis.reservedDraft);
    const values = this.draftService.validateReservation(reserved);
    const item = await this.repository.finalize({
      analysisId: analysis.id,
      title: values.draft.title!,
      startAt: values.startAt,
      endAt: values.endAt,
      timeZone: values.draft.timeZone,
      location: values.draft.location,
      notes: values.draft.notes,
      reminderMinutesBeforeStart: values.draft.reminderMinutesBeforeStart,
      androidCalendarId: body.data.androidCalendarId,
      androidEventId: body.data.androidEventId,
    });
    return this.mapItemWithFreshToken(item);
  }

  async cancel(id: string): Promise<void> {
    const analysis = await this.repository.findAnalysis(id);
    if (!analysis) return;
    if (analysis.status === CalendarAnalysisStatus.CONFIRMED) {
      throw new CalendarApiException(
        HttpStatus.CONFLICT,
        'ITEM_ALREADY_CONFIRMED',
        'Delete the saved calendar item instead.',
      );
    }
    const storageKey = await this.repository.deleteDraft(id);
    if (storageKey) await this.storage.delete(storageKey);
  }

  async listItems(): Promise<unknown[]> {
    const items = await this.repository.listItems();
    return items.map((item) => this.mapExistingItem(item));
  }

  async getItem(id: string): Promise<unknown> {
    return this.mapItemWithFreshToken(await this.requireItem(id));
  }

  async getScreenshot(
    id: string,
    token: string | undefined,
  ): Promise<{ bytes: Buffer; mimeType: string }> {
    const item = await this.requireItem(id);
    if (
      !token ||
      !this.storage.tokenMatches(token, item.screenshot.accessTokenHash)
    ) {
      throw new CalendarApiException(
        HttpStatus.FORBIDDEN,
        'INVALID_SCREENSHOT_TOKEN',
        'Screenshot access token is missing or invalid.',
      );
    }
    return {
      bytes: await this.storage.read(item.screenshot.storageKey),
      mimeType: item.screenshot.mimeType,
    };
  }

  async deleteItem(id: string): Promise<void> {
    const storageKey = await this.repository.deleteItem(id);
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
    if (analysis.calendarItem) {
      return this.mapItemWithFreshToken(analysis.calendarItem);
    }
    return this.mapAnalysis(analysis, true);
  }

  private mapAnalysis(analysis: AnalysisRecord, reused: boolean): unknown {
    return {
      outcome: 'draft',
      reused,
      analysisId: analysis.id,
      expiresAt: analysis.expiresAt.toISOString(),
      draft: calendarDraftSchema.parse(analysis.draft),
    };
  }

  private async mapItemWithFreshToken(
    item: CalendarItemRecord,
  ): Promise<unknown> {
    const token = this.storage.issueAccessToken();
    await this.repository.replaceScreenshotToken(
      item.screenshotId,
      token.accessTokenHash,
    );
    return this.mapExistingItem(item, token.accessToken);
  }

  private mapExistingItem(
    item: CalendarItemRecord,
    accessToken?: string,
  ): unknown {
    const optional = item.optionalFields as {
      location?: string | null;
      notes?: string | null;
      reminderMinutesBeforeStart?: number | null;
    };
    return {
      outcome: 'existing_item',
      reused: true,
      item: {
        id: item.id,
        title: item.title,
        startAt: item.startAt.toISOString(),
        endAt: item.endAt.toISOString(),
        timeZone: item.timeZone,
        location: optional.location ?? null,
        notes: optional.notes ?? null,
        reminderMinutesBeforeStart: optional.reminderMinutesBeforeStart ?? null,
        androidCalendarId: item.androidCalendarId,
        androidEventId: item.androidEventId,
        createdAt: item.createdAt.toISOString(),
        screenshot: accessToken
          ? {
              url: `/api/calendar-items/${item.id}/screenshot`,
              accessToken,
            }
          : undefined,
      },
    };
  }

  private assertDraftActive(analysis: AnalysisRecord): void {
    if (this.isExpiredUnconfirmed(analysis)) {
      throw new CalendarApiException(
        HttpStatus.NOT_FOUND,
        'ANALYSIS_NOT_FOUND',
        'Calendar draft was not found or has expired.',
      );
    }
  }

  private isExpiredUnconfirmed(analysis: AnalysisRecord): boolean {
    return (
      analysis.status !== CalendarAnalysisStatus.CONFIRMED &&
      analysis.expiresAt.getTime() <= Date.now()
    );
  }

  private async requireAnalysis(id: string): Promise<AnalysisRecord> {
    const analysis = await this.repository.findAnalysis(id);
    if (!analysis) {
      throw new CalendarApiException(
        HttpStatus.NOT_FOUND,
        'ANALYSIS_NOT_FOUND',
        'Calendar draft was not found or has expired.',
      );
    }
    return analysis;
  }

  private async requireItem(id: string): Promise<CalendarItemRecord> {
    const item = await this.repository.findItem(id);
    if (!item) {
      throw new CalendarApiException(
        HttpStatus.NOT_FOUND,
        'CALENDAR_ITEM_NOT_FOUND',
        'Calendar item was not found.',
      );
    }
    return item;
  }
}
