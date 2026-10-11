import { HttpStatus, Injectable } from '@nestjs/common';
import { z } from 'zod';
import { AnalysisApiException } from '../analysis/analysis-api.exception';
import {
  type AnalysisRecord,
  AnalysisRepository,
  type ItemRecord,
} from '../analysis/analysis.repository';
import type {
  AgentExtraction,
  AnalysisContext,
} from '../analysis/analysis.schemas';
import type { KindHandler, NewItem } from '../analysis/kind-handler';
import { AnalysisKind, AnalysisStatus } from '../generated/prisma/client';
import { CalendarDraftService } from './calendar-draft.service';
import {
  type CalendarDraft,
  calendarDraftSchema,
  calendarItemPayloadSchema,
  finalizeCalendarItemSchema,
  reservationDraftSchema,
} from './calendar.schemas';

@Injectable()
export class CalendarHandler implements KindHandler {
  readonly kind = AnalysisKind.CALENDAR;
  readonly wireKind = 'calendar';

  constructor(
    private readonly repository: AnalysisRepository,
    private readonly draftService: CalendarDraftService,
  ) {}

  draftFromExtraction(
    extraction: AgentExtraction,
    context: AnalysisContext,
  ): CalendarDraft {
    return this.draftService.fromExtraction(extraction, context);
  }

  parseDraft(draft: unknown): unknown {
    return calendarDraftSchema.parse(draft);
  }

  /**
   * Calendar only. Freezes the validated values before the client writes the
   * Android event, so `buildItem` can trust them and ignore the request body.
   */
  async reserve(analysis: AnalysisRecord, input: unknown): Promise<unknown> {
    const values = this.draftService.validateReservation(input);
    const reserved = await this.repository.reserve(analysis.id, values.draft);
    return {
      analysisId: reserved.id,
      kind: this.wireKind,
      status: 'reserved',
      draft: values.draft,
      startAt: values.startAt.toISOString(),
      endAt: values.endAt.toISOString(),
    };
  }

  buildItem(analysis: AnalysisRecord, input: unknown): NewItem {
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
    return {
      externalId: body.data.androidEventId,
      payload: calendarItemPayloadSchema.parse({
        title: values.draft.title,
        startAt: values.startAt.toISOString(),
        endAt: values.endAt.toISOString(),
        timeZone: values.draft.timeZone,
        location: values.draft.location,
        notes: values.draft.notes,
        reminderMinutesBeforeStart: values.draft.reminderMinutesBeforeStart,
        androidCalendarId: body.data.androidCalendarId,
      }),
    };
  }

  itemFields(item: ItemRecord): Record<string, unknown> {
    return {
      ...calendarItemPayloadSchema.parse(item.payload),
      androidEventId: z.string().parse(item.externalId),
    };
  }
}
