import { Injectable } from '@nestjs/common';
import {
  PlaySubscriptionState,
  Prisma,
  type PlaySubscription,
} from '../generated/prisma/client';
import { PrismaService } from '../prisma/prisma.service';
import type { PlayPurchase } from './play-developer-api';

export type PlaySubscriptionRecord = PlaySubscription;

@Injectable()
export class PlaySubscriptionRepository {
  constructor(private readonly prisma: PrismaService) {}

  /** By token alone: a token is unique at Google, and the caller checks the owner. */
  findByToken(purchaseToken: string): Promise<PlaySubscriptionRecord | null> {
    return this.prisma.playSubscription.findUnique({
      where: { purchaseToken },
    });
  }

  findByUser(userId: string): Promise<PlaySubscriptionRecord[]> {
    return this.prisma.playSubscription.findMany({ where: { userId } });
  }

  async userExists(userId: string): Promise<boolean> {
    const count = await this.prisma.user.count({ where: { id: userId } });
    return count === 1;
  }

  /**
   * Stores what Google answered. The row keeps its first user: the update
   * does not write `userId`. Two requests with a new token at the same moment
   * both end with the one row.
   */
  async store(
    userId: string,
    purchaseToken: string,
    purchase: PlayPurchase,
    now: Date,
  ): Promise<PlaySubscriptionRecord> {
    const copy = {
      productId: purchase.productId,
      basePlanId: purchase.basePlanId,
      state: purchase.state,
      expiresAt: purchase.expiresAt,
      autoRenewing: purchase.autoRenewing,
      acknowledged: purchase.acknowledged,
      checkedAt: now,
    };
    const upsert = () =>
      this.prisma.playSubscription.upsert({
        where: { purchaseToken },
        create: { userId, purchaseToken, ...copy },
        update: copy,
      });
    try {
      return await upsert();
    } catch (error) {
      // The other request created the row between the read and the write.
      const raced =
        error instanceof Prisma.PrismaClientKnownRequestError &&
        error.code === 'P2002';
      if (!raced) throw error;
      return upsert();
    }
  }

  async markAcknowledged(purchaseToken: string): Promise<void> {
    await this.prisma.playSubscription.updateMany({
      where: { purchaseToken },
      data: { acknowledged: true },
    });
  }

  /** A token that a newer purchase replaced, or that Google forgot. */
  async expire(purchaseToken: string, now: Date): Promise<void> {
    await this.prisma.playSubscription.updateMany({
      where: { purchaseToken },
      data: { state: PlaySubscriptionState.EXPIRED, checkedAt: now },
    });
  }

  /**
   * Tokens to read again from Google: not expired in the database, and past
   * their end time (or with none). The oldest check comes first.
   */
  async dueForCheck(now: Date, take: number): Promise<string[]> {
    const rows = await this.prisma.playSubscription.findMany({
      where: {
        state: { not: PlaySubscriptionState.EXPIRED },
        OR: [{ expiresAt: null }, { expiresAt: { lt: now } }],
      },
      orderBy: { checkedAt: 'asc' },
      take,
      select: { purchaseToken: true },
    });
    return rows.map((row) => row.purchaseToken);
  }
}
