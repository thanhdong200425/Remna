import { HttpStatus, Injectable } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { AnalysisApiException } from '../analysis/analysis-api.exception';
import { Plan } from '../generated/prisma/client';
import { UsageRepository } from './usage.repository';

/**
 * How many onboarding sample scans of one account are free. The app has two
 * samples. The app says which upload is a sample, so this number is the most
 * a changed app can get for free.
 */
export const SAMPLE_SCAN_LIMIT = 2;

/**
 * AI calls per week = this factor × the scan limit. A scan with no result is
 * given back, so without this second limit a user could send unreadable
 * pictures with no end.
 */
const AI_CALL_FACTOR = 3;

const WEEK_MS = 7 * 24 * 60 * 60 * 1_000;

/**
 * What `reserve` took. `release` gives exactly that back, also when the AI
 * call ends in the next week.
 */
export type ScanTicket =
  | { type: 'weekly'; userId: string; weekStart: Date }
  | { type: 'sample'; userId: string }
  // A kind switch on a sample. It takes nothing.
  | { type: 'free' };

/** Why a reserved scan is given back. */
export type ReleaseReason =
  // The AI answered, but there is no result for the user.
  | 'no_result'
  // The AI did not answer (timeout, not reachable).
  | 'server_error';

export type UsageResponse = {
  plan: 'free' | 'pro';
  used: number;
  limit: number;
  resetsAt: string;
};

/**
 * The weekly scan limit of a user.
 *
 * A scan is a new screenshot with a result, or a kind switch with a result.
 * The scan is taken before the AI call and given back when there is no
 * result. So two requests at the same moment cannot pass the limit together.
 */
@Injectable()
export class ScanUsageService {
  constructor(
    private readonly repository: UsageRepository,
    private readonly config: ConfigService,
  ) {}

  /** Throws `429 SCAN_LIMIT_REACHED` when the user has no scan left. */
  async reserve(
    userId: string,
    options: { sample: boolean },
    now = new Date(),
  ): Promise<ScanTicket> {
    if (
      options.sample &&
      (await this.repository.takeSample(userId, SAMPLE_SCAN_LIMIT))
    ) {
      return { type: 'sample', userId };
    }

    const weekStart = weekStartOf(now);
    const limit = this.limitOf(await this.repository.planOf(userId));
    const taken = await this.repository.take(
      userId,
      weekStart,
      limit,
      limit * AI_CALL_FACTOR,
    );
    if (!taken) throw scanLimitReached();
    return { type: 'weekly', userId, weekStart };
  }

  /** Idempotent only per ticket: call it once for one `reserve`. */
  async release(ticket: ScanTicket, reason: ReleaseReason): Promise<void> {
    if (ticket.type === 'free') return;
    if (ticket.type === 'sample') {
      await this.repository.giveSampleBack(ticket.userId);
      return;
    }
    await this.repository.giveBack(
      ticket.userId,
      ticket.weekStart,
      reason === 'server_error',
    );
  }

  async usageOf(userId: string, now = new Date()): Promise<UsageResponse> {
    const weekStart = weekStartOf(now);
    const plan = await this.repository.planOf(userId);
    const limit = this.limitOf(plan);
    const row = await this.repository.find(userId, weekStart);
    // With every AI call used, the next scan is refused. The app must show
    // no scan left then, also when fewer scans had a result.
    const blocked = (row?.aiCalls ?? 0) >= limit * AI_CALL_FACTOR;
    return {
      plan: plan === Plan.PRO ? 'pro' : 'free',
      used: blocked ? limit : Math.min(row?.used ?? 0, limit),
      limit,
      resetsAt: new Date(weekStart.getTime() + WEEK_MS).toISOString(),
    };
  }

  async setPlan(userId: string, plan: 'free' | 'pro'): Promise<void> {
    await this.repository.setPlan(
      userId,
      plan === 'pro' ? Plan.PRO : Plan.FREE,
    );
  }

  private limitOf(plan: Plan): number {
    return this.config.getOrThrow<number>(
      plan === Plan.PRO
        ? 'SCAN_LIMIT_PRO_PER_WEEK'
        : 'SCAN_LIMIT_FREE_PER_WEEK',
    );
  }
}

/** Monday 00:00 UTC of the week of `now`. */
export function weekStartOf(now: Date): Date {
  const day = Date.UTC(
    now.getUTCFullYear(),
    now.getUTCMonth(),
    now.getUTCDate(),
  );
  // getUTCDay: Sunday is 0. Monday must be 0 days back, Sunday 6 days back.
  const daysSinceMonday = (now.getUTCDay() + 6) % 7;
  return new Date(day - daysSinceMonday * 24 * 60 * 60 * 1_000);
}

function scanLimitReached(): AnalysisApiException {
  return new AnalysisApiException(
    HttpStatus.TOO_MANY_REQUESTS,
    'SCAN_LIMIT_REACHED',
    'You used all your scans for this week.',
  );
}
