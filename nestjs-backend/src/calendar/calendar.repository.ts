import { Injectable } from '@nestjs/common';
import { CalendarAnalysisStatus, Prisma } from '../generated/prisma/client';
import { PrismaService } from '../prisma/prisma.service';
import type { CalendarDraft, ReservationDraft } from './calendar.schemas';
import type { ValidatedImage } from './image-validator.service';

const itemInclude = {
  screenshot: true,
} satisfies Prisma.CalendarItemInclude;

const analysisInclude = {
  screenshot: true,
  calendarItem: { include: itemInclude },
} satisfies Prisma.CalendarAnalysisInclude;

export type AnalysisRecord = Prisma.CalendarAnalysisGetPayload<{
  include: typeof analysisInclude;
}>;
export type CalendarItemRecord = Prisma.CalendarItemGetPayload<{
  include: typeof itemInclude;
}>;

@Injectable()
export class CalendarRepository {
  constructor(private readonly prisma: PrismaService) {}

  findDuplicate(
    idempotencyKey: string,
    sha256: string,
  ): Promise<AnalysisRecord | null> {
    return this.prisma.calendarAnalysis.findFirst({
      where: {
        OR: [{ idempotencyKey }, { screenshot: { sha256 } }],
      },
      include: analysisInclude,
    });
  }

  findAnalysis(id: string): Promise<AnalysisRecord | null> {
    return this.prisma.calendarAnalysis.findUnique({
      where: { id },
      include: analysisInclude,
    });
  }

  async createAnalysis(input: {
    image: ValidatedImage;
    storageKey: string;
    accessTokenHash: string;
    idempotencyKey: string;
    model: string;
    attemptCount: number;
    draft: CalendarDraft;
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

      return transaction.calendarAnalysis.create({
        data: {
          screenshotId: screenshot.id,
          idempotencyKey: input.idempotencyKey,
          model: input.model,
          attemptCount: input.attemptCount,
          draft: input.draft,
          expiresAt: input.expiresAt,
        },
        include: analysisInclude,
      });
    });
  }

  reserve(id: string, draft: ReservationDraft): Promise<AnalysisRecord> {
    return this.prisma.calendarAnalysis.update({
      where: { id },
      data: {
        status: CalendarAnalysisStatus.RESERVED,
        reservedDraft: draft,
      },
      include: analysisInclude,
    });
  }

  async finalize(input: {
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

      const analysis = await transaction.calendarAnalysis.findUniqueOrThrow({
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
      await transaction.calendarAnalysis.update({
        where: { id: input.analysisId },
        data: {
          status: CalendarAnalysisStatus.CONFIRMED,
          expiresAt: new Date('9999-12-31T23:59:59.999Z'),
        },
      });
      await transaction.screenshot.update({
        where: { id: analysis.screenshotId },
        data: { purgeAt: null },
      });
      return item;
    });
  }

  listItems(): Promise<CalendarItemRecord[]> {
    return this.prisma.calendarItem.findMany({
      orderBy: { createdAt: 'desc' },
      include: itemInclude,
    });
  }

  findItem(id: string): Promise<CalendarItemRecord | null> {
    return this.prisma.calendarItem.findUnique({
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
    if (!analysis || analysis.status === CalendarAnalysisStatus.CONFIRMED) {
      return null;
    }
    await this.prisma.screenshot.delete({
      where: { id: analysis.screenshotId },
    });
    return analysis.screenshot.storageKey;
  }

  async deleteItem(id: string): Promise<string | null> {
    const item = await this.findItem(id);
    if (!item) return null;
    await this.prisma.screenshot.delete({
      where: { id: item.screenshotId },
    });
    return item.screenshot.storageKey;
  }

  async expiredDrafts(now: Date): Promise<AnalysisRecord[]> {
    return this.prisma.calendarAnalysis.findMany({
      where: {
        expiresAt: { lte: now },
        status: { not: CalendarAnalysisStatus.CONFIRMED },
      },
      include: analysisInclude,
    });
  }
}
