import { HttpStatus, Injectable, Logger } from '@nestjs/common';
import {
  type RateLimiterAbstract,
  RateLimiterRes,
} from 'rate-limiter-flexible';
import { AnalysisApiException } from '../analysis/analysis-api.exception';
import { AuthApiException } from '../auth/auth-api.exception';
import { RateLimiterFactory } from '../auth/auth-rate-limiter.service';
import { Plan } from '../generated/prisma/client';
import { weekStartOf } from './scan-usage.service';
import { UsageRepository } from './usage.repository';

export const WORD_LOOKUP_LIMIT_FREE_PER_WEEK = 3;
export const WORD_LOOKUP_LIMIT_PRO_PER_WEEK = 30;
export const WORD_LOOKUP_LIMIT_PER_MINUTE = 5;

export type WordLookupTicket = { userId: string; weekStart: Date };

/** Separate from scans, including when the vocabulary draft is a sample. */
@Injectable()
export class WordLookupUsageService {
  private readonly logger = new Logger(WordLookupUsageService.name);
  private readonly burst: RateLimiterAbstract;

  constructor(
    private readonly repository: UsageRepository,
    factory: RateLimiterFactory,
  ) {
    this.burst = factory.create({
      keyPrefix: 'rl:word-lookup',
      points: WORD_LOOKUP_LIMIT_PER_MINUTE,
      duration: 60,
    });
  }

  async reserve(userId: string, now = new Date()): Promise<WordLookupTicket> {
    const weekStart = weekStartOf(now);
    const plan = await this.repository.planOf(userId);
    const limit =
      plan === Plan.PRO
        ? WORD_LOOKUP_LIMIT_PRO_PER_WEEK
        : WORD_LOOKUP_LIMIT_FREE_PER_WEEK;
    if (!(await this.repository.takeWordLookup(userId, weekStart, limit))) {
      throw new AnalysisApiException(
        HttpStatus.TOO_MANY_REQUESTS,
        'WORD_LOOKUP_LIMIT_REACHED',
        'You have reached the word lookup limit for this week. Try again next week.',
      );
    }

    try {
      await this.burst.consume(userId);
    } catch (error) {
      // No model call ran. A refused attempt must not use the weekly budget.
      await this.repository.giveWordLookupBack(userId, weekStart);
      if (error instanceof RateLimiterRes) {
        throw new AuthApiException(
          HttpStatus.TOO_MANY_REQUESTS,
          'RATE_LIMITED',
          'Too many word lookups. Try again shortly.',
          {
            retryAfterSeconds: Math.max(
              1,
              Math.ceil(error.msBeforeNext / 1_000),
            ),
          },
        );
      }
      this.logger.warn('Word lookup rate limit store failed');
      throw new AnalysisApiException(
        HttpStatus.SERVICE_UNAVAILABLE,
        'ANALYSIS_UNAVAILABLE',
        'Word lookup is unavailable. Try again.',
      );
    }
    return { userId, weekStart };
  }

  /** Refund once on a system error. Minute attempts are deliberately retained. */
  async release(ticket: WordLookupTicket): Promise<void> {
    await this.repository.giveWordLookupBack(ticket.userId, ticket.weekStart);
  }
}
