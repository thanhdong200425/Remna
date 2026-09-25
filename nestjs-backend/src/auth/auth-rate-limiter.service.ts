import { Inject, Injectable, Logger } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import type { Redis } from 'ioredis';
import {
  type RateLimiterAbstract,
  RateLimiterRedis,
  RateLimiterRes,
} from 'rate-limiter-flexible';
import { REDIS_CLIENT } from '../redis/redis.module';
import { authErrors } from './auth-api.exception';

/** Starting values from docs/auth-contract.md. Change them after reading real logs. */
const RULES = {
  'check-device': { points: 10, duration: 60 },
  'check-ip': { points: 30, duration: 60 },
  'login-email': { points: 5, duration: 15 * 60 },
  'login-ip': { points: 20, duration: 60 },
  'send-cooldown': { points: 1, duration: 60 },
  'send-email': { points: 5, duration: 60 * 60 },
  'send-ip': { points: 20, duration: 60 * 60 },
  'code-ip': { points: 30, duration: 60 },
  'google-ip': { points: 20, duration: 60 },
  'refresh-ip': { points: 60, duration: 60 },
} as const;

export type RateLimitRule = keyof typeof RULES;

export const RESEND_AFTER_SECONDS = RULES['send-cooldown'].duration;
const LOGIN_BLOCK_SECONDS = 15 * 60;
const DAY_SECONDS = 24 * 60 * 60;

export type LimiterOptions = {
  keyPrefix: string;
  points: number;
  duration: number;
};

/** Tests swap the Redis store for `RateLimiterMemory`. */
export abstract class RateLimiterFactory {
  abstract create(options: LimiterOptions): RateLimiterAbstract;
}

@Injectable()
export class RedisRateLimiterFactory extends RateLimiterFactory {
  constructor(@Inject(REDIS_CLIENT) private readonly redis: Redis) {
    super();
  }

  create(options: LimiterOptions): RateLimiterAbstract {
    return new RateLimiterRedis({
      storeClient: this.redis,
      rejectIfRedisNotReady: true,
      ...options,
    });
  }
}

/**
 * Every check fails closed: when Redis cannot count, the route answers
 * AUTH_UNAVAILABLE instead of allowing the try.
 */
@Injectable()
export class AuthRateLimiter {
  private readonly logger = new Logger(AuthRateLimiter.name);
  private readonly limiters: Record<RateLimitRule, RateLimiterAbstract>;
  private readonly dailyEmails: RateLimiterAbstract;
  private readonly dailyEmailCap: number;

  constructor(factory: RateLimiterFactory, config: ConfigService) {
    this.limiters = Object.fromEntries(
      Object.entries(RULES).map(([rule, limits]) => [
        rule,
        factory.create({ keyPrefix: `rl:${rule}`, ...limits }),
      ]),
    ) as Record<RateLimitRule, RateLimiterAbstract>;
    this.dailyEmailCap = config.getOrThrow<number>('EMAIL_DAILY_CAP');
    // One key per UTC day; the TTL only has to outlive that day.
    this.dailyEmails = factory.create({
      keyPrefix: 'rl:send-daily',
      points: this.dailyEmailCap,
      duration: 2 * DAY_SECONDS,
    });
  }

  /** Consumes one point per rule, in order. Throws RATE_LIMITED on the first full rule. */
  async consume(checks: [RateLimitRule, string][]): Promise<void> {
    for (const [rule, key] of checks) {
      try {
        await this.limiters[rule].consume(key);
      } catch (error) {
        throw this.toException(error);
      }
    }
  }

  /** Throws RATE_LIMITED while the email is blocked after failed logins. */
  async assertLoginAllowed(emailKey: string): Promise<void> {
    const state = await this.read(this.limiters['login-email'], emailKey);
    if (state && state.remainingPoints <= 0) {
      throw authErrors.rateLimited(toSeconds(state.msBeforeNext));
    }
  }

  /** The 5th failure blocks the email for 15 minutes. */
  async recordLoginFailure(emailKey: string): Promise<void> {
    const limiter = this.limiters['login-email'];
    try {
      const state = await limiter.consume(emailKey);
      if (state.remainingPoints <= 0) {
        await limiter.block(emailKey, LOGIN_BLOCK_SECONDS);
      }
    } catch (error) {
      if (error instanceof RateLimiterRes) return; // Already blocked.
      throw this.toException(error);
    }
  }

  async resetLoginFailures(emailKey: string): Promise<void> {
    try {
      await this.limiters['login-email'].delete(emailKey);
    } catch (error) {
      throw this.toException(error);
    }
  }

  /** Checks the daily cap without counting. */
  async assertDailyEmailAvailable(): Promise<void> {
    const state = await this.read(this.dailyEmails, utcDay());
    if (state && state.consumedPoints >= this.dailyEmailCap) {
      throw authErrors.emailLimitReached(secondsUntilNextUtcDay());
    }
  }

  /** Counts one email that is about to be sent. */
  async consumeDailyEmail(): Promise<void> {
    try {
      await this.dailyEmails.consume(utcDay());
    } catch (error) {
      if (error instanceof RateLimiterRes) {
        throw authErrors.emailLimitReached(secondsUntilNextUtcDay());
      }
      throw this.toException(error);
    }
  }

  private async read(
    limiter: RateLimiterAbstract,
    key: string,
  ): Promise<RateLimiterRes | null> {
    try {
      return await limiter.get(key);
    } catch (error) {
      throw this.toException(error);
    }
  }

  private toException(error: unknown): Error {
    if (error instanceof RateLimiterRes) {
      return authErrors.rateLimited(toSeconds(error.msBeforeNext));
    }
    this.logger.warn('Rate limit store failed');
    return authErrors.authUnavailable();
  }
}

function toSeconds(ms: number): number {
  return Math.max(1, Math.ceil(ms / 1_000));
}

function utcDay(now = new Date()): string {
  return now.toISOString().slice(0, 10);
}

function secondsUntilNextUtcDay(now = new Date()): number {
  const next = Date.UTC(
    now.getUTCFullYear(),
    now.getUTCMonth(),
    now.getUTCDate() + 1,
  );
  return toSeconds(next - now.getTime());
}
