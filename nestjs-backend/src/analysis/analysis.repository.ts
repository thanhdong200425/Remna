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

/** The draft was deleted after the service read it but before it could save. */
export class AnalysisNotFoundError extends Error {
  constructor() {
    super('Analysis no longer exists');
    this.name = 'AnalysisNotFoundError';
  }
}

/**
 * Product rows belong to one user. A method that reads or deletes a row for a
 * request takes `userId` and puts it in the `where`, so a row of another user
 * is the same as a row that does not exist. Never load by `id` alone and
 * check the owner after.
 */
@Injectable()
export class AnalysisRepository {
  constructor(private readonly prisma: PrismaService) {}

  /** The same key or the same image, from this user only. */
  findDuplicate(
    userId: string,
    idempotencyKey: string,
    sha256: string,
  ): Promise<AnalysisRecord | null> {
    return this.prisma.analysis.findFirst({
      where: {
        userId,
        OR: [{ idempotencyKey }, { screenshot: { sha256 } }],
      },
      include: analysisInclude,
    });
  }

  findAnalysis(userId: string, id: string): Promise<AnalysisRecord | null> {
    return this.prisma.analysis.findFirst({
      where: { id, userId },
      include: analysisInclude,
    });
  }

  async createAnalysis(input: {
    userId: string;
    image: ValidatedImage;
    storageKey: string;
    accessTokenHash: string;
    idempotencyKey: string;
    kind: AnalysisKind;
    /** Every kind the agent saw, `kind` first. */
    detectedKinds: AnalysisKind[];
    model: string;
    attemptCount: number;
    draft: Prisma.InputJsonObject;
    expiresAt: Date;
    /** A free onboarding sample. A kind switch on it is free too. */
    sample?: boolean;
  }): Promise<AnalysisRecord> {
    return this.prisma.$transaction(async (transaction) => {
      const screenshot = await transaction.screenshot.create({
        data: {
          userId: input.userId,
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
          userId: input.userId,
          screenshotId: screenshot.id,
          idempotencyKey: input.idempotencyKey,
          kind: input.kind,
          detectedKinds: input.detectedKinds,
          model: input.model,
          attemptCount: input.attemptCount,
          draft: input.draft,
          expiresAt: input.expiresAt,
          sample: input.sample ?? false,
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
   * Moves a draft to another kind and removes a reservation. Returns null when
   * the draft was confirmed or switched by another request in the meantime:
   * the agent call before this write takes seconds, so the row is checked
   * again in the `where` and nothing is written when it changed.
   */
  async switchKind(input: {
    userId: string;
    id: string;
    fromKind: AnalysisKind;
    kind: AnalysisKind;
    draft: Prisma.InputJsonObject;
    otherDrafts: Prisma.InputJsonObject;
  }): Promise<AnalysisRecord | null> {
    const { count } = await this.prisma.analysis.updateMany({
      where: {
        id: input.id,
        userId: input.userId,
        kind: input.fromKind,
        status: { not: AnalysisStatus.CONFIRMED },
      },
      data: {
        kind: input.kind,
        draft: input.draft,
        otherDrafts: input.otherDrafts,
        status: AnalysisStatus.DRAFT,
        reservedDraft: Prisma.DbNull,
      },
    });
    return count === 0 ? null : this.findAnalysis(input.userId, input.id);
  }

  /**
   * Stores that the agent found nothing of one kind. The next request for
   * that kind then needs no agent call.
   */
  async rememberMissingKind(
    userId: string,
    id: string,
    otherDrafts: Prisma.InputJsonObject,
  ): Promise<void> {
    await this.prisma.analysis.updateMany({
      where: { id, userId, status: { not: AnalysisStatus.CONFIRMED } },
      data: { otherDrafts },
    });
  }

  /**
   * Takes the switch lock of a draft. Returns the end time of the lock, or
   * null when another request holds it. The end time is also the key for the
   * unlock.
   *
   * One conditional update, so PostgreSQL lets exactly one of two requests at
   * the same moment pass. A lock that ended counts as free.
   */
  async lockKindSwitch(
    userId: string,
    id: string,
    now: Date,
    until: Date,
  ): Promise<Date | null> {
    const { count } = await this.prisma.analysis.updateMany({
      where: {
        id,
        userId,
        status: { not: AnalysisStatus.CONFIRMED },
        OR: [{ switchLockedUntil: null }, { switchLockedUntil: { lte: now } }],
      },
      data: { switchLockedUntil: until },
    });
    return count === 1 ? until : null;
  }

  /**
   * Gives the switch lock back. Does nothing when another request took the
   * lock after it ended.
   */
  async unlockKindSwitch(
    userId: string,
    id: string,
    until: Date,
  ): Promise<void> {
    await this.prisma.analysis.updateMany({
      where: { id, userId, switchLockedUntil: until },
      data: { switchLockedUntil: null },
    });
  }

  /**
   * The one write path for a confirmed item of any kind. Idempotent: a second
   * call for the same analysis returns the item the first one created.
   *
   * The caller has loaded the analysis with its `userId`. The item gets the
   * owner of that analysis, so the two can never differ.
   */
  async finalizeItem(input: {
    analysisId: string;
    kind: AnalysisKind;
    payload: Prisma.InputJsonObject;
    externalId: string | null;
  }): Promise<ItemRecord> {
    return this.prisma.$transaction(async (transaction) => {
      if (!(await this.lockScreenshot(transaction, input.analysisId))) {
        throw new AnalysisNotFoundError();
      }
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
          userId: analysis.userId,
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

  listItems(userId: string): Promise<ItemRecord[]> {
    return this.prisma.item.findMany({
      where: { userId },
      orderBy: { createdAt: 'desc' },
      include: itemInclude,
    });
  }

  findItem(userId: string, id: string): Promise<ItemRecord | null> {
    return this.prisma.item.findFirst({
      where: { id, userId },
      include: itemInclude,
    });
  }

  /**
   * Sets the id an item has in the other app. A new id replaces the old one.
   *
   * `kind` is in the `where`, so the route of one kind can never change an
   * item of another kind, for example the Android event id of an event.
   * `'taken'`: another item of this user and kind has that id already.
   */
  async linkExternalId(input: {
    userId: string;
    id: string;
    kind: AnalysisKind;
    externalId: string;
  }): Promise<'linked' | 'missing' | 'taken'> {
    try {
      const { count } = await this.prisma.item.updateMany({
        where: { id: input.id, userId: input.userId, kind: input.kind },
        data: { externalId: input.externalId },
      });
      return count === 0 ? 'missing' : 'linked';
    } catch (error) {
      if (
        error instanceof Prisma.PrismaClientKnownRequestError &&
        error.code === 'P2002'
      ) {
        return 'taken';
      }
      throw error;
    }
  }

  /** Every screenshot file of one user, for account deletion. */
  async screenshotKeysOf(userId: string): Promise<string[]> {
    const screenshots = await this.prisma.screenshot.findMany({
      where: { userId },
      select: { storageKey: true },
    });
    return screenshots.map((screenshot) => screenshot.storageKey);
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

  async deleteDraft(userId: string, id: string): Promise<string | null> {
    return this.prisma.$transaction(async (transaction) => {
      if (!(await this.lockScreenshot(transaction, id, userId))) return null;
      // Read after the lock: finalize may have committed while we waited.
      const analysis = await transaction.analysis.findFirst({
        where: { id, userId },
        include: { screenshot: true },
      });
      if (!analysis || analysis.status === AnalysisStatus.CONFIRMED) {
        return null;
      }
      await transaction.screenshot.delete({
        where: { id: analysis.screenshotId },
      });
      return analysis.screenshot.storageKey;
    });
  }

  async deleteItem(userId: string, id: string): Promise<string | null> {
    const item = await this.findItem(userId, id);
    if (!item) return null;
    await this.prisma.screenshot.delete({ where: { id: item.screenshotId } });
    return item.screenshot.storageKey;
  }

  /** Of every user. Only the cleanup job calls this. */
  async expiredDrafts(now: Date): Promise<AnalysisRecord[]> {
    return this.prisma.analysis.findMany({
      where: {
        expiresAt: { lte: now },
        status: { not: AnalysisStatus.CONFIRMED },
      },
      include: analysisInclude,
    });
  }

  /**
   * Finalize and draft deletion take the same parent-row lock before reading
   * or writing children. Keeping the screenshot locked also prevents its
   * cascade from deleting an item while finalize is still committing.
   * PostgreSQL releases the lock when the surrounding transaction ends.
   */
  private async lockScreenshot(
    transaction: Prisma.TransactionClient,
    analysisId: string,
    userId?: string,
  ): Promise<boolean> {
    const owner =
      userId === undefined
        ? Prisma.empty
        : Prisma.sql`AND a."userId" = ${userId}::uuid`;
    const rows = await transaction.$queryRaw<{ id: string }[]>`
      SELECT s.id
      FROM "Screenshot" AS s
      JOIN "Analysis" AS a ON a."screenshotId" = s.id
      WHERE a.id = ${analysisId}::uuid
        ${owner}
      FOR UPDATE OF s
    `;
    return rows.length > 0;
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
