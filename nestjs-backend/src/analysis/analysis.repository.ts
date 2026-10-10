import { Injectable } from '@nestjs/common';
import {
  AnalysisKind,
  AnalysisStatus,
  Prisma,
} from '../generated/prisma/client';
import { PrismaService } from '../prisma/prisma.service';
import type { ReservationDraft } from '../calendar/calendar.schemas';
import type { VocabularyDraft } from '../vocabulary/vocabulary.schemas';
import type { ValidatedImage } from './image-validator.service';

/** Confirmed rows never expire; this sentinel keeps them out of every expiry query. */
const NEVER_EXPIRES = new Date('9999-12-31T23:59:59.999Z');

const itemInclude = {
  screenshot: true,
} satisfies Prisma.ItemInclude;

const analysisInclude = {
  screenshot: true,
  item: { include: itemInclude },
} satisfies Prisma.AnalysisInclude;

export type AnalysisRecord = Prisma.AnalysisGetPayload<{
  include: typeof analysisInclude;
}>;
export type ItemRecord = Prisma.ItemGetPayload<{
  include: typeof itemInclude;
}>;

@Injectable()
export class AnalysisRepository {
  constructor(private readonly prisma: PrismaService) {}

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
    draft: Prisma.InputJsonObject;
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

  /**
   * The one write path for a confirmed item of any kind. Idempotent: a second
   * call for the same analysis returns the item the first one created.
   */
  async finalizeItem(input: {
    analysisId: string;
    kind: AnalysisKind;
    payload: Prisma.InputJsonObject;
    externalId: string | null;
  }): Promise<ItemRecord> {
    return this.prisma.$transaction(async (transaction) => {
      const existing = await transaction.item.findUnique({
        where: { analysisId: input.analysisId },
        include: itemInclude,
      });
      if (existing) return existing;

      const analysis = await transaction.analysis.findUniqueOrThrow({
        where: { id: input.analysisId },
      });
      const item = await transaction.item.create({
        data: {
          analysisId: analysis.id,
          screenshotId: analysis.screenshotId,
          kind: input.kind,
          payload: input.payload,
          externalId: input.externalId,
        },
        include: itemInclude,
      });
      await this.confirm(transaction, analysis.id, analysis.screenshotId);
      return item;
    });
  }

  listItems(): Promise<ItemRecord[]> {
    return this.prisma.item.findMany({
      orderBy: { createdAt: 'desc' },
      include: itemInclude,
    });
  }

  findItem(id: string): Promise<ItemRecord | null> {
    return this.prisma.item.findUnique({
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

  async deleteItem(id: string): Promise<string | null> {
    const item = await this.findItem(id);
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
