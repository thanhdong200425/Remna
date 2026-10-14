import { HttpStatus, Injectable, Logger } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { z } from 'zod';
import { AnalysisApiException } from '../analysis/analysis-api.exception';
import { PlaySubscriptionState } from '../generated/prisma/client';
import { ScanUsageService } from '../usage/scan-usage.service';
import {
  PlayApiUnavailableError,
  PlayDeveloperApi,
  type PlayPurchase,
} from './play-developer-api';
import { PlaySubscriptionRepository } from './play-subscription.repository';

const purchaseSchema = z.object({
  purchaseToken: z.string().min(1).max(2_000),
});

const userIdSchema = z.uuid();

export type PlanResponse = { plan: 'free' | 'pro' };

/**
 * Is the user paid with this purchase? `CANCELED` means that the purchase
 * will not renew: the user is paid until the end time.
 */
export function isEntitled(
  row: { state: PlaySubscriptionState; expiresAt: Date | null },
  now: Date,
): boolean {
  if (
    row.state === PlaySubscriptionState.ACTIVE ||
    row.state === PlaySubscriptionState.IN_GRACE_PERIOD
  ) {
    return true;
  }
  return (
    row.state === PlaySubscriptionState.CANCELED &&
    row.expiresAt !== null &&
    row.expiresAt.getTime() > now.getTime()
  );
}

/**
 * Remnas Pro bought through Google Play.
 *
 * Google is the source. The server never trusts what the app says about a
 * purchase: it reads the purchase from Google by its token, stores a copy, and
 * sets `User.plan` from the copies. Every method reads the current state, so a
 * repeated request or a late notification changes nothing (idempotent).
 */
@Injectable()
export class PlaySubscriptionService {
  private readonly logger = new Logger(PlaySubscriptionService.name);
  private readonly productId: string;

  constructor(
    private readonly repository: PlaySubscriptionRepository,
    private readonly api: PlayDeveloperApi,
    private readonly usage: ScanUsageService,
    config: ConfigService,
  ) {
    this.productId = config.getOrThrow<string>('GOOGLE_PLAY_PRODUCT_ID');
  }

  /** The app sends the token of a purchase the user just made, or restored. */
  async register(
    userId: string,
    input: unknown,
    now = new Date(),
  ): Promise<PlanResponse> {
    const body = purchaseSchema.safeParse(input ?? {});
    if (!body.success) throw invalidPurchase();
    const token = body.data.purchaseToken;

    const purchase = await this.read(token);
    if (!purchase || purchase.productId !== this.productId) {
      throw invalidPurchase();
    }
    const stored = await this.repository.findByToken(token);
    const ownedByOther =
      (stored !== null && stored.userId !== userId) ||
      (purchase.accountId !== null && purchase.accountId !== userId);
    if (ownedByOther) {
      throw new AnalysisApiException(
        HttpStatus.CONFLICT,
        'PURCHASE_OF_ANOTHER_ACCOUNT',
        'This purchase belongs to another Remnas account.',
      );
    }

    const plan = await this.apply(userId, token, purchase, now);
    if (purchase.state === PlaySubscriptionState.PENDING) {
      // The row is stored, so the notification of the payment can finish it.
      throw new AnalysisApiException(
        HttpStatus.CONFLICT,
        'PURCHASE_PENDING',
        'Google Play is still checking this payment.',
      );
    }
    return { plan };
  }

  /**
   * For a Google notification and the hourly check. It finds the user from
   * the stored row, else from the account id the app gave to Google. A token
   * with no user is skipped. Throws `PlayApiUnavailableError` when Google
   * cannot be asked, so the caller can try again later.
   */
  async refresh(purchaseToken: string, now = new Date()): Promise<void> {
    const purchase = await this.api.getSubscription(purchaseToken);
    const stored = await this.repository.findByToken(purchaseToken);

    if (!purchase) {
      // Google keeps a purchase for about 60 days after it ends.
      if (!stored) return;
      await this.repository.expire(purchaseToken, now);
      await this.setPlanOf(stored.userId, now);
      return;
    }
    if (purchase.productId !== this.productId) return;

    const userId = stored?.userId ?? (await this.knownUser(purchase.accountId));
    if (!userId) {
      this.logger.warn('A Google Play purchase has no Remnas user');
      return;
    }
    await this.apply(userId, purchaseToken, purchase, now);
  }

  /** The tokens the hourly check reads again. */
  dueForCheck(now: Date, take: number): Promise<string[]> {
    return this.repository.dueForCheck(now, take);
  }

  private async apply(
    userId: string,
    token: string,
    purchase: PlayPurchase,
    now: Date,
  ): Promise<'free' | 'pro'> {
    await this.repository.store(userId, token, purchase, now);
    if (purchase.linkedPurchaseToken) {
      await this.repository.expire(purchase.linkedPurchaseToken, now);
    }
    // After the row is stored: Google refunds a purchase that nobody
    // acknowledged within 3 days, and only a stored purchase gives a plan.
    if (
      !purchase.acknowledged &&
      purchase.state === PlaySubscriptionState.ACTIVE
    ) {
      await this.acknowledge(token, purchase.productId);
    }
    const plan = await this.setPlanOf(userId, now);
    this.logger.log(`Play purchase of user ${userId}: ${purchase.state}`);
    return plan;
  }

  /** A failed call is tried again by the next notification or check. */
  private async acknowledge(token: string, productId: string): Promise<void> {
    try {
      await this.api.acknowledge(productId, token);
      await this.repository.markAcknowledged(token);
    } catch (error) {
      if (!(error instanceof PlayApiUnavailableError)) throw error;
      this.logger.warn('Could not acknowledge a Google Play purchase');
    }
  }

  private async setPlanOf(userId: string, now: Date): Promise<'free' | 'pro'> {
    const rows = await this.repository.findByUser(userId);
    const plan = rows.some((row) => isEntitled(row, now)) ? 'pro' : 'free';
    await this.usage.setPlan(userId, plan);
    return plan;
  }

  private async knownUser(accountId: string | null): Promise<string | null> {
    const id = userIdSchema.safeParse(accountId);
    if (!id.success) return null;
    return (await this.repository.userExists(id.data)) ? id.data : null;
  }

  private async read(token: string): Promise<PlayPurchase | null> {
    try {
      return await this.api.getSubscription(token);
    } catch (error) {
      if (!(error instanceof PlayApiUnavailableError)) throw error;
      this.logger.warn(error.message);
      throw new AnalysisApiException(
        HttpStatus.SERVICE_UNAVAILABLE,
        'BILLING_UNAVAILABLE',
        'Purchases cannot be checked right now. Try again later.',
      );
    }
  }
}

function invalidPurchase(): AnalysisApiException {
  return new AnalysisApiException(
    HttpStatus.BAD_REQUEST,
    'INVALID_PURCHASE',
    'Google Play does not know this purchase.',
  );
}
