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
/** Independent of the two successful free samples. Monday 00:00 UTC reset. */
export const SAMPLE_AI_CALL_LIMIT_PER_WEEK = 3;

/**
 * AI calls per week = this factor × the scan limit. A scan with no result is
 * given back, so without this second limit a user could send unreadable
 * pictures with no end.
 */
const AI_CALL_FACTOR = 3;

const WEEK_MS = 7 * 24 * 60 * 60 * 1_000;

/**
 * The budgets reserved for a request. Releases use the ticket's original
 * week, even when the AI call finishes after the next week has started.
 */
export type ScanTicket =
  | { type: 'weekly'; userId: string; weekStart: Date; sampleAiCall?: true }
  | { type: 'sample'; userId: string; weekStart: Date }
  | { type: 'sample_switch'; userId: string; weekStart: Date };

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
    const weekStart = weekStartOf(now);
    if (options.sample) {
      await this.reserveSampleAiCall(userId, weekStart);
      try {
        if (await this.repository.takeSample(userId, SAMPLE_SCAN_LIMIT)) {
          return { type: 'sample', userId, weekStart };
        }
        return {
          ...(await this.reserveWeekly(userId, weekStart)),
          sampleAiCall: true,
        };
      } catch (error) {
        // No AI call ran if the normal quota refused the request.
        await this.repository.giveSampleAiCallBack(userId, weekStart);
        throw error;
      }
    }
    return this.reserveWeekly(userId, weekStart);
  }

  /** Sample kind switches share the sample budget, but cost no normal scan. */
  async reserveSampleSwitch(
    userId: string,
    now = new Date(),
  ): Promise<ScanTicket> {
    const weekStart = weekStartOf(now);
    await this.reserveSampleAiCall(userId, weekStart);
    return { type: 'sample_switch', userId, weekStart };
  }

  private async reserveSampleAiCall(
    userId: string,
    weekStart: Date,
  ): Promise<void> {
    if (
      !(await this.repository.takeSampleAiCall(
        userId,
        weekStart,
        SAMPLE_AI_CALL_LIMIT_PER_WEEK,
      ))
    ) {
      throw new AnalysisApiException(
        HttpStatus.TOO_MANY_REQUESTS,
        'SAMPLE_LIMIT_REACHED',
        'You have reached the sample limit for this week. Try again next week.',
      );
    }
  }

  private async reserveWeekly(
    userId: string,
    weekStart: Date,
  ): Promise<Extract<ScanTicket, { type: 'weekly' }>> {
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
    if (ticket.type === 'sample') {
      await this.repository.giveSampleBack(ticket.userId);
    } else if (ticket.type === 'weekly') {
      await this.repository.giveBack(
        ticket.userId,
        ticket.weekStart,
        reason === 'server_error',
      );
    }
    const sampleCall = ticket.type !== 'weekly' || ticket.sampleAiCall === true;
    if (sampleCall && reason === 'server_error') {
      await this.repository.giveSampleAiCallBack(
        ticket.userId,
        ticket.weekStart,
      );
    }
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
