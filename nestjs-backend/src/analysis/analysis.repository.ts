import { Injectable } from '@nestjs/common';
import {
  AnalysisKind,
  AnalysisStatus,
  Prisma,
} from '../generated/prisma/client';
import { PrismaService } from '../prisma/prisma.service';
import type {
  CalendarDraft,
  ReservationDraft,
} from '../calendar/calendar.schemas';
import type { VocabularyDraft } from '../vocabulary/vocabulary.schemas';
import type { ValidatedImage } from './image-validator.service';

/** Confirmed rows never expire; this sentinel keeps them out of every expiry query. */
const NEVER_EXPIRES = new Date('9999-12-31T23:59:59.999Z');

const itemInclude = {
  screenshot: true,
} satisfies Prisma.CalendarItemInclude;

const analysisInclude = {
  screenshot: true,
  calendarItem: { include: itemInclude },
  vocabularyItem: { include: itemInclude },
} satisfies Prisma.AnalysisInclude;

export type AnalysisRecord = Prisma.AnalysisGetPayload<{
  include: typeof analysisInclude;
}>;
export type CalendarItemRecord = Prisma.CalendarItemGetPayload<{
  include: typeof itemInclude;
}>;
export type VocabularyItemRecord = Prisma.VocabularyItemGetPayload<{
  include: typeof itemInclude;
}>;

export type AnalysisItem =
  | { kind: 'calendar'; record: CalendarItemRecord }
  | { kind: 'vocabulary'; record: VocabularyItemRecord };

@Injectable()
export class AnalysisRepository {
  constructor(private readonly prisma: PrismaService) {}

  /** The confirmed item behind an analysis, of whichever kind, if it exists. */
  itemOf(analysis: AnalysisRecord): AnalysisItem | null {
    if (analysis.calendarItem) {
      return { kind: 'calendar', record: analysis.calendarItem };
    }
    if (analysis.vocabularyItem) {
      return { kind: 'vocabulary', record: analysis.vocabularyItem };
    }
    return null;
  }

  findDuplicate(
    idempotencyKey: string,
    sha256: string,
  ): Promise<AnalysisRecord | null> {
    return this.prisma.analysis.findFirst({
      where: {
        OR: [{ idempotencyKey }, { screenshot: { sha256 } }],
      },
      include: analysisInclude,
    });
  }

  findAnalysis(id: string): Promise<AnalysisRecord | null> {
    return this.prisma.analysis.findUnique({
      where: { id },
      include: analysisInclude,
    });
  }

  async createAnalysis(input: {
    image: ValidatedImage;
    storageKey: string;
    accessTokenHash: string;
    idempotencyKey: string;
    kind: AnalysisKind;
    model: string;
    attemptCount: number;
    draft: CalendarDraft | VocabularyDraft;
    expiresAt: Date;
  }): Promise<AnalysisRecord> {
    return this.prisma.$transaction(async (transaction) => {
      const screenshot = await transaction.screenshot.create({
        data: {
          sha256: input.image.sha256,
          mimeType: input.image.mimeType,
          byteSize: input.image.byteSize,
          width: input.image.width,
          height: input.image.height,
          storageKey: input.storageKey,
          accessTokenHash: input.accessTokenHash,
          purgeAt: input.expiresAt,
        },
      });

      return transaction.analysis.create({
        data: {
          screenshotId: screenshot.id,
          idempotencyKey: input.idempotencyKey,
          kind: input.kind,
          model: input.model,
          attemptCount: input.attemptCount,
          draft: input.draft,
          expiresAt: input.expiresAt,
        },
        include: analysisInclude,
      });
    });
  }

  /** Used by the vocabulary typed-word fallback to append a generated card. */
  updateDraft(id: string, draft: VocabularyDraft): Promise<AnalysisRecord> {
    return this.prisma.analysis.update({
      where: { id },
      data: { draft },
      include: analysisInclude,
    });
  }

  reserve(id: string, draft: ReservationDraft): Promise<AnalysisRecord> {
    return this.prisma.analysis.update({
      where: { id },
      data: {
        status: AnalysisStatus.RESERVED,
        reservedDraft: draft,
      },
      include: analysisInclude,
    });
  }

  async finalizeCalendar(input: {
    analysisId: string;
    title: string;
    startAt: Date;
    endAt: Date;
    timeZone: string;
    location: string | null;
    notes: string | null;
    reminderMinutesBeforeStart: number | null;
    androidCalendarId: string;
    androidEventId: string;
  }): Promise<CalendarItemRecord> {
    return this.prisma.$transaction(async (transaction) => {
      const existing = await transaction.calendarItem.findUnique({
        where: { analysisId: input.analysisId },
        include: itemInclude,
      });
      if (existing) return existing;

      const analysis = await transaction.analysis.findUniqueOrThrow({
        where: { id: input.analysisId },
      });
      const item = await transaction.calendarItem.create({
        data: {
          analysisId: analysis.id,
          screenshotId: analysis.screenshotId,
          title: input.title,
          startAt: input.startAt,
          endAt: input.endAt,
          timeZone: input.timeZone,
          androidCalendarId: input.androidCalendarId,
          androidEventId: input.androidEventId,
          optionalFields: {
            location: input.location,
            notes: input.notes,
            reminderMinutesBeforeStart: input.reminderMinutesBeforeStart,
          },
        },
        include: itemInclude,
      });
      await this.confirm(transaction, analysis.id, analysis.screenshotId);
      return item;
    });
  }

  async finalizeVocabulary(input: {
    analysisId: string;
    term: string;
    definition: string;
    partOfSpeech: string | null;
    pronunciation: string | null;
    example: string | null;
    sourceSentence: string | null;
  }): Promise<VocabularyItemRecord> {
    return this.prisma.$transaction(async (transaction) => {
      const existing = await transaction.vocabularyItem.findUnique({
        where: { analysisId: input.analysisId },
        include: itemInclude,
      });
      if (existing) return existing;

      const analysis = await transaction.analysis.findUniqueOrThrow({
        where: { id: input.analysisId },
      });
      const item = await transaction.vocabularyItem.create({
        data: {
          analysisId: analysis.id,
          screenshotId: analysis.screenshotId,
          term: input.term,
          definition: input.definition,
          partOfSpeech: input.partOfSpeech,
          pronunciation: input.pronunciation,
          example: input.example,
          sourceSentence: input.sourceSentence,
        },
        include: itemInclude,
      });
      await this.confirm(transaction, analysis.id, analysis.screenshotId);
      return item;
    });
  }

  listCalendarItems(): Promise<CalendarItemRecord[]> {
    return this.prisma.calendarItem.findMany({
      orderBy: { createdAt: 'desc' },
      include: itemInclude,
    });
  }

  findCalendarItem(id: string): Promise<CalendarItemRecord | null> {
    return this.prisma.calendarItem.findUnique({
      where: { id },
      include: itemInclude,
    });
  }

  listVocabularyItems(): Promise<VocabularyItemRecord[]> {
    return this.prisma.vocabularyItem.findMany({
      orderBy: { createdAt: 'desc' },
      include: itemInclude,
    });
  }

  findVocabularyItem(id: string): Promise<VocabularyItemRecord | null> {
    return this.prisma.vocabularyItem.findUnique({
      where: { id },
      include: itemInclude,
    });
  }

  async replaceScreenshotToken(
    screenshotId: string,
    accessTokenHash: string,
  ): Promise<void> {
    await this.prisma.screenshot.update({
      where: { id: screenshotId },
      data: { accessTokenHash },
    });
  }

  async deleteDraft(id: string): Promise<string | null> {
    const analysis = await this.findAnalysis(id);
    if (!analysis || analysis.status === AnalysisStatus.CONFIRMED) {
      return null;
    }
    await this.prisma.screenshot.delete({
      where: { id: analysis.screenshotId },
    });
    return analysis.screenshot.storageKey;
  }

  async deleteCalendarItem(id: string): Promise<string | null> {
    const item = await this.findCalendarItem(id);
    if (!item) return null;
    await this.prisma.screenshot.delete({ where: { id: item.screenshotId } });
    return item.screenshot.storageKey;
  }

  async deleteVocabularyItem(id: string): Promise<string | null> {
    const item = await this.findVocabularyItem(id);
    if (!item) return null;
    await this.prisma.screenshot.delete({ where: { id: item.screenshotId } });
    return item.screenshot.storageKey;
  }

  async expiredDrafts(now: Date): Promise<AnalysisRecord[]> {
    return this.prisma.analysis.findMany({
      where: {
        expiresAt: { lte: now },
        status: { not: AnalysisStatus.CONFIRMED },
      },
      include: analysisInclude,
    });
  }

  /** Flip retention from transient to permanent once an item exists. */
  private async confirm(
    transaction: Prisma.TransactionClient,
    analysisId: string,
    screenshotId: string,
  ): Promise<void> {
    await transaction.analysis.update({
      where: { id: analysisId },
      data: { status: AnalysisStatus.CONFIRMED, expiresAt: NEVER_EXPIRES },
    });
    await transaction.screenshot.update({
      where: { id: screenshotId },
      data: { purgeAt: null },
    });
  }
}
