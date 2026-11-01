import { Injectable } from '@nestjs/common';
import { Plan } from '../generated/prisma/client';
import { PrismaService } from '../prisma/prisma.service';

export type ScanUsageRow = { used: number; aiCalls: number };

/** Every query has `userId` in its `where`, like the other product rows. */
@Injectable()
export class UsageRepository {
  constructor(private readonly prisma: PrismaService) {}

  /** A user that is gone counts as FREE. The request fails later on its own. */
  async planOf(userId: string): Promise<Plan> {
    const user = await this.prisma.user.findUnique({
      where: { id: userId },
      select: { plan: true },
    });
    return user?.plan ?? Plan.FREE;
  }

  async setPlan(userId: string, plan: Plan): Promise<void> {
    await this.prisma.user.updateMany({
      where: { id: userId },
      data: { plan },
    });
  }

  async find(userId: string, weekStart: Date): Promise<ScanUsageRow | null> {
    return this.prisma.scanUsage.findUnique({
      where: { userId_weekStart: { userId, weekStart } },
      select: { used: true, aiCalls: true },
    });
  }

  /**
   * Adds one scan and one AI call, only while both are under their limit.
   * Returns false when a limit is reached.
   *
   * One statement, so PostgreSQL checks and adds in one step. Two requests at
   * the same moment cannot both take the last scan.
   */
  async take(
    userId: string,
    weekStart: Date,
    limit: number,
    aiCallLimit: number,
  ): Promise<boolean> {
    if (limit < 1) return false;
    const rows = await this.prisma.$queryRaw<{ used: number }[]>`
      INSERT INTO "ScanUsage" ("userId", "weekStart", "used", "aiCalls")
      VALUES (${userId}::uuid, ${weekStart}::date, 1, 1)
      ON CONFLICT ("userId", "weekStart") DO UPDATE
        SET "used" = "ScanUsage"."used" + 1,
            "aiCalls" = "ScanUsage"."aiCalls" + 1
        WHERE "ScanUsage"."used" < ${limit}
          AND "ScanUsage"."aiCalls" < ${aiCallLimit}
      RETURNING "used"
    `;
    return rows.length === 1;
  }

  /** Gives one scan back. `aiCall` also gives the AI call back. */
  async giveBack(
    userId: string,
    weekStart: Date,
    aiCall: boolean,
  ): Promise<void> {
    await this.prisma.scanUsage.updateMany({
      where: { userId, weekStart, used: { gt: 0 } },
      data: {
        used: { decrement: 1 },
        ...(aiCall ? { aiCalls: { decrement: 1 } } : {}),
      },
    });
  }

  /** Atomically takes one call from the independent weekly sample budget. */
  async takeSampleAiCall(
    userId: string,
    weekStart: Date,
    limit: number,
  ): Promise<boolean> {
    const rows = await this.prisma.$queryRaw<{ sampleAiCalls: number }[]>`
      INSERT INTO "ScanUsage" ("userId", "weekStart", "sampleAiCalls")
      VALUES (${userId}::uuid, ${weekStart}::date, 1)
      ON CONFLICT ("userId", "weekStart") DO UPDATE
        SET "sampleAiCalls" = "ScanUsage"."sampleAiCalls" + 1
        WHERE "ScanUsage"."sampleAiCalls" < ${limit}
      RETURNING "sampleAiCalls"
    `;
    return rows.length === 1;
  }

  async giveSampleAiCallBack(userId: string, weekStart: Date): Promise<void> {
    await this.prisma.scanUsage.updateMany({
      where: { userId, weekStart, sampleAiCalls: { gt: 0 } },
      data: { sampleAiCalls: { decrement: 1 } },
    });
  }

  /** Reserve before the model call, including calls with no useful definition. */
  async takeWordLookup(
    userId: string,
    weekStart: Date,
    limit: number,
  ): Promise<boolean> {
    const rows = await this.prisma.$queryRaw<{ wordLookupCalls: number }[]>`
      INSERT INTO "ScanUsage" ("userId", "weekStart", "wordLookupCalls")
      VALUES (${userId}::uuid, ${weekStart}::date, 1)
      ON CONFLICT ("userId", "weekStart") DO UPDATE
        SET "wordLookupCalls" = "ScanUsage"."wordLookupCalls" + 1
        WHERE "ScanUsage"."wordLookupCalls" < ${limit}
      RETURNING "wordLookupCalls"
    `;
    return rows.length === 1;
  }

  async giveWordLookupBack(userId: string, weekStart: Date): Promise<void> {
    await this.prisma.scanUsage.updateMany({
      where: { userId, weekStart, wordLookupCalls: { gt: 0 } },
      data: { wordLookupCalls: { decrement: 1 } },
    });
  }

  /** Takes one free sample scan. Returns false when none is left. */
  async takeSample(userId: string, limit: number): Promise<boolean> {
    const { count } = await this.prisma.user.updateMany({
      where: { id: userId, sampleScansUsed: { lt: limit } },
      data: { sampleScansUsed: { increment: 1 } },
    });
    return count === 1;
  }

  async giveSampleBack(userId: string): Promise<void> {
    await this.prisma.user.updateMany({
      where: { id: userId, sampleScansUsed: { gt: 0 } },
      data: { sampleScansUsed: { decrement: 1 } },
    });
  }
}
