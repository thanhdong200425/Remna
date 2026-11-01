import {
  RateLimiterMemory,
  type RateLimiterAbstract,
} from 'rate-limiter-flexible';
import {
  RateLimiterFactory,
  type LimiterOptions,
} from '../auth/auth-rate-limiter.service';
import { Plan } from '../generated/prisma/client';
import type { UsageRepository } from './usage.repository';
import { WordLookupUsageService } from './word-lookup-usage.service';

class MemoryFactory extends RateLimiterFactory {
  create(options: LimiterOptions): RateLimiterAbstract {
    return new RateLimiterMemory(options);
  }
}

describe(WordLookupUsageService.name, () => {
  const repository = {
    planOf: jest.fn(),
    takeWordLookup: jest.fn(),
    giveWordLookupBack: jest.fn(),
  };
  let service: WordLookupUsageService;

  beforeEach(() => {
    jest.resetAllMocks();
    repository.planOf.mockResolvedValue(Plan.FREE);
    repository.takeWordLookup.mockResolvedValue(true);
    repository.giveWordLookupBack.mockResolvedValue(undefined);
    service = new WordLookupUsageService(
      repository as unknown as UsageRepository,
      new MemoryFactory(),
    );
  });

  it.each([
    [Plan.FREE, 3],
    [Plan.PRO, 30],
  ])('reserves the %s weekly limit of %i', async (plan, limit) => {
    repository.planOf.mockResolvedValue(plan);
    const ticket = await service.reserve(
      'user',
      new Date('2026-11-01T12:00:00Z'),
    );
    expect(repository.takeWordLookup).toHaveBeenCalledWith(
      'user',
      new Date('2026-10-26T00:00:00Z'),
      limit,
    );
    expect(ticket.weekStart.toISOString()).toBe('2026-10-26T00:00:00.000Z');
  });

  it('does not refund a weekly reservation that was refused', async () => {
    repository.takeWordLookup.mockResolvedValue(false);
    await expect(service.reserve('user')).rejects.toMatchObject({
      status: 429,
      response: { code: 'WORD_LOOKUP_LIMIT_REACHED' },
    });
    expect(repository.giveWordLookupBack).not.toHaveBeenCalled();
  });

  it('retains all five minute attempts when weekly lookups are refunded', async () => {
    for (let index = 0; index < 5; index += 1) {
      await service.release(await service.reserve('user'));
    }
    await expect(service.reserve('user')).rejects.toMatchObject({
      status: 429,
      response: { code: 'RATE_LIMITED' },
      details: { retryAfterSeconds: expect.any(Number) as unknown },
    });
    // Five system-error refunds, plus the rejected sixth reservation.
    expect(repository.giveWordLookupBack).toHaveBeenCalledTimes(6);
    await expect(service.reserve('another-user')).resolves.toMatchObject({
      userId: 'another-user',
    });
  });

  it('allows another attempt when the minute window expires', async () => {
    jest.useFakeTimers();
    try {
      for (let index = 0; index < 5; index += 1) await service.reserve('user');
      await expect(service.reserve('user')).rejects.toMatchObject({
        status: 429,
      });
      jest.advanceTimersByTime(60_001);
      await expect(service.reserve('user')).resolves.toMatchObject({
        userId: 'user',
      });
    } finally {
      jest.useRealTimers();
    }
  });

  it('refunds the original week if a system error finishes in a new week', async () => {
    const ticket = await service.reserve(
      'user',
      new Date('2026-11-01T23:59:59Z'),
    );
    await service.reserve('user', new Date('2026-11-02T00:00:01Z'));
    await service.release(ticket);
    expect(repository.giveWordLookupBack).toHaveBeenCalledWith(
      'user',
      new Date('2026-10-26T00:00:00Z'),
    );
  });

  it('fails closed and refunds the weekly reservation when Redis is unavailable', async () => {
    const burst = new RateLimiterMemory({ points: 5, duration: 60 });
    burst.consume = jest
      .fn()
      .mockRejectedValue(new Error('Synthetic Redis failure'));
    service = new WordLookupUsageService(
      repository as unknown as UsageRepository,
      { create: () => burst },
    );
    await expect(service.reserve('user')).rejects.toMatchObject({
      status: 503,
      response: { code: 'ANALYSIS_UNAVAILABLE' },
    });
    expect(repository.giveWordLookupBack).toHaveBeenCalledTimes(1);
  });
});
