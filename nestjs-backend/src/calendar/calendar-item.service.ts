import { HttpStatus, Injectable } from '@nestjs/common';
import { AnalysisApiException } from '../analysis/analysis-api.exception';
import {
  type AnalysisRecord,
  AnalysisRepository,
  type CalendarItemRecord,
} from '../analysis/analysis.repository';
import { ScreenshotAccessService } from '../analysis/screenshot-access.service';
import { AnalysisStatus } from '../generated/prisma/client';
import { CalendarDraftService } from './calendar-draft.service';
import {
  calendarDraftSchema,
  finalizeCalendarItemSchema,
  reservationDraftSchema,
} from './calendar.schemas';

@Injectable()
export class CalendarItemService {
  constructor(
    private readonly repository: AnalysisRepository,
    private readonly draftService: CalendarDraftService,
    private readonly screenshots: ScreenshotAccessService,
  ) {}

  parseDraft(draft: unknown): unknown {
    return calendarDraftSchema.parse(draft);
  }

  async reserve(analysis: AnalysisRecord, input: unknown): Promise<unknown> {
    const values = this.draftService.validateReservation(input);
    const reserved = await this.repository.reserve(analysis.id, values.draft);
    return {
      analysisId: reserved.id,
      kind: 'calendar',
      status: 'reserved',
      draft: values.draft,
      startAt: values.startAt.toISOString(),
      endAt: values.endAt.toISOString(),
    };
  }

  async finalize(analysis: AnalysisRecord, input: unknown): Promise<unknown> {
    const body = finalizeCalendarItemSchema.safeParse(input);
    if (!body.success) {
      throw new AnalysisApiException(
        HttpStatus.BAD_REQUEST,
        'INVALID_ANDROID_EVENT',
        'Android calendar and event IDs are required.',
      );
    }
    if (
      analysis.status !== AnalysisStatus.RESERVED ||
      !analysis.reservedDraft
    ) {
      throw new AnalysisApiException(
        HttpStatus.CONFLICT,
        'DRAFT_NOT_RESERVED',
        'Reserve the edited draft before creating the Android event.',
      );
    }

    const reserved = reservationDraftSchema.parse(analysis.reservedDraft);
    const values = this.draftService.validateReservation(reserved);
    const item = await this.repository.finalizeCalendar({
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
    return this.mapWithFreshToken(item);
  }

  async listItems(): Promise<unknown[]> {
    const items = await this.repository.listCalendarItems();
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
    return this.repository.deleteCalendarItem(id);
  }

  async mapWithFreshToken(item: CalendarItemRecord): Promise<unknown> {
    const access = await this.screenshots.issue(
      item.screenshotId,
      `/api/calendar-items/${item.id}/screenshot`,
    );
    return this.mapExisting(item, access);
  }

  mapExisting(
    item: CalendarItemRecord,
    screenshot?: { url: string; accessToken: string },
  ): unknown {
    const optional = item.optionalFields as {
      location?: string | null;
      notes?: string | null;
      reminderMinutesBeforeStart?: number | null;
    };
    return {
      outcome: 'existing_item',
      kind: 'calendar',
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
        screenshot,
      },
    };
  }

  private async requireItem(id: string): Promise<CalendarItemRecord> {
    const item = await this.repository.findCalendarItem(id);
    if (!item) {
      throw new AnalysisApiException(
        HttpStatus.NOT_FOUND,
        'CALENDAR_ITEM_NOT_FOUND',
        'Calendar item was not found.',
      );
    }
    return item;
  }
}
