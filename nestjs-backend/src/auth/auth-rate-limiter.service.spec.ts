import type { ConfigService } from '@nestjs/config';
import {
  type RateLimiterAbstract,
  RateLimiterMemory,
} from 'rate-limiter-flexible';
import { AuthApiException } from './auth-api.exception';
import {
  AuthRateLimiter,
  type LimiterOptions,
  RateLimiterFactory,
} from './auth-rate-limiter.service';

class MemoryFactory extends RateLimiterFactory {
  create(options: LimiterOptions): RateLimiterAbstract {
    return new RateLimiterMemory(options);
  }
}

class BrokenStoreFactory extends RateLimiterFactory {
  create(options: LimiterOptions): RateLimiterAbstract {
    const limiter = new RateLimiterMemory(options);
    const down = () =>
      Promise.reject(new Error('Redis connection is not ready'));
    limiter.consume = down;
    limiter.get = down;
    return limiter;
  }
}

function config(dailyCap = 90): ConfigService {
  return { getOrThrow: () => dailyCap } as unknown as ConfigService;
}

async function failure(promise: Promise<unknown>) {
  const error: unknown = await promise.catch((caught: unknown) => caught);
  if (!(error instanceof AuthApiException)) throw new Error('no failure');
  return {
    code: error.code,
    retryAfter: error.details.retryAfterSeconds,
  };
}

describe(AuthRateLimiter.name, () => {
  it('answers RATE_LIMITED with Retry-After when a rule is full', async () => {
    const limiter = new AuthRateLimiter(new MemoryFactory(), config());

    await limiter.consume([['send-cooldown', 'email-key']]);
    const result = await failure(
      limiter.consume([['send-cooldown', 'email-key']]),
    );

    expect(result.code).toBe('RATE_LIMITED');
    expect(result.retryAfter).toBeGreaterThan(0);
    expect(result.retryAfter).toBeLessThanOrEqual(60);
  });

  it('keeps keys and rules apart', async () => {
    const limiter = new AuthRateLimiter(new MemoryFactory(), config());

    await limiter.consume([['send-cooldown', 'email-a']]);
    await expect(
      limiter.consume([
        ['send-cooldown', 'email-b'],
        ['send-email', 'email-a'],
      ]),
    ).resolves.toBeUndefined();
  });

  it('stops at the first full rule and does not count the later ones', async () => {
    const limiter = new AuthRateLimiter(new MemoryFactory(), config());
    const ip = '203.0.113.9';

    for (let attempt = 1; attempt <= 30; attempt += 1) {
      await limiter.consume([['check-ip', ip]]);
    }
    const result = await failure(
      limiter.consume([
        ['check-ip', ip],
        ['check-device', 'device-a'],
      ]),
    );
    expect(result.code).toBe('RATE_LIMITED');

    // check-device still has all 10 points: the full check-ip rule stopped
    // the call before check-device was touched.
    for (let attempt = 1; attempt <= 10; attempt += 1) {
      await expect(
        limiter.consume([['check-device', 'device-a']]),
      ).resolves.toBeUndefined();
    }
  });

  it('blocks an email for 15 minutes after the 5th failed login', async () => {
    const limiter = new AuthRateLimiter(new MemoryFactory(), config());

    for (let attempt = 1; attempt <= 4; attempt += 1) {
      await limiter.recordLoginFailure('email-key');
    }
    await expect(
      limiter.assertLoginAllowed('email-key'),
    ).resolves.toBeUndefined();

    await limiter.recordLoginFailure('email-key');
    const result = await failure(limiter.assertLoginAllowed('email-key'));

    expect(result.code).toBe('RATE_LIMITED');
    expect(result.retryAfter).toBeGreaterThan(14 * 60);
  });

  it('lets a successful login clear the failures', async () => {
    const limiter = new AuthRateLimiter(new MemoryFactory(), config());
    for (let attempt = 1; attempt <= 4; attempt += 1) {
      await limiter.recordLoginFailure('email-key');
    }

    await limiter.resetLoginFailures('email-key');
    await limiter.recordLoginFailure('email-key');

    await expect(
      limiter.assertLoginAllowed('email-key'),
    ).resolves.toBeUndefined();
  });

  it('stops sending at the daily email cap until the next UTC day', async () => {
    const limiter = new AuthRateLimiter(new MemoryFactory(), config(2));

    await limiter.consumeDailyEmail();
    await limiter.assertDailyEmailAvailable();
    await limiter.consumeDailyEmail();

    const checked = await failure(limiter.assertDailyEmailAvailable());
    const consumed = await failure(limiter.consumeDailyEmail());
    expect(checked.code).toBe('EMAIL_LIMIT_REACHED');
    expect(consumed.code).toBe('EMAIL_LIMIT_REACHED');
    expect(checked.retryAfter).toBeLessThanOrEqual(24 * 60 * 60);
  });

  it('fails closed with AUTH_UNAVAILABLE when the store is down', async () => {
    const limiter = new AuthRateLimiter(new BrokenStoreFactory(), config());

    await expect(
      failure(limiter.consume([['login-ip', '203.0.113.7']])),
    ).resolves.toMatchObject({ code: 'AUTH_UNAVAILABLE' });
    await expect(
      failure(limiter.assertLoginAllowed('email-key')),
    ).resolves.toMatchObject({ code: 'AUTH_UNAVAILABLE' });
    await expect(
      failure(limiter.assertDailyEmailAvailable()),
    ).resolves.toMatchObject({ code: 'AUTH_UNAVAILABLE' });
  });
});
