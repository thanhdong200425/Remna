import { HttpStatus } from '@nestjs/common';
import type { ConfigService } from '@nestjs/config';
import { Plan } from '../generated/prisma/client';
import {
  SAMPLE_SCAN_LIMIT,
  ScanUsageService,
  weekStartOf,
} from './scan-usage.service';
import type { UsageRepository } from './usage.repository';

const userId = '0b8c6f0e-2c1d-4b8e-9d5e-1f2a3b4c5d6e';
// A Wednesday. Its week starts on Monday 2026-10-12.
const now = new Date('2026-10-14T09:30:00.000Z');
const weekStart = new Date('2026-10-12T00:00:00.000Z');

describe('weekStartOf', () => {
  it.each([
    ['a Wednesday', '2026-10-14T09:30:00.000Z', '2026-10-12'],
    [
      'Monday 00:00, the first moment of a week',
      '2026-10-12T00:00:00.000Z',
      '2026-10-12',
    ],
    [
      'Sunday 23:59, the last moment of a week',
      '2026-10-18T23:59:59.999Z',
      '2026-10-12',
    ],
    [
      'a week that starts in the year before',
      '2027-01-01T12:00:00.000Z',
      '2026-12-28',
    ],
  ])('gives the Monday for %s', (_name, moment, monday) => {
    expect(weekStartOf(new Date(moment)).toISOString()).toBe(
      `${monday}T00:00:00.000Z`,
    );
  });
});

describe(ScanUsageService.name, () => {
  const repository = {
    planOf: jest.fn(),
    setPlan: jest.fn(),
    find: jest.fn(),
    take: jest.fn(),
    giveBack: jest.fn(),
    takeSample: jest.fn(),
    giveSampleBack: jest.fn(),
  };
  const limits: Record<string, number> = {
    SCAN_LIMIT_FREE_PER_WEEK: 3,
    SCAN_LIMIT_PRO_PER_WEEK: 30,
  };
  const config = { getOrThrow: (key: string) => limits[key] };
  const service = new ScanUsageService(
    repository as unknown as UsageRepository,
    config as unknown as ConfigService,
  );

  beforeEach(() => {
    jest.resetAllMocks();
    repository.planOf.mockResolvedValue(Plan.FREE);
    repository.take.mockResolvedValue(true);
  });

  it('takes a scan of this week with the free limit, and 3 times as many AI calls', async () => {
    await expect(
      service.reserve(userId, { sample: false }, now),
    ).resolves.toEqual({ type: 'weekly', userId, weekStart });

    expect(repository.take).toHaveBeenCalledWith(userId, weekStart, 3, 9);
    expect(repository.takeSample).not.toHaveBeenCalled();
  });

  it('uses the Pro limit for a Pro user', async () => {
    repository.planOf.mockResolvedValue(Plan.PRO);

    await service.reserve(userId, { sample: false }, now);

    expect(repository.take).toHaveBeenCalledWith(userId, weekStart, 30, 90);
  });

  it('answers SCAN_LIMIT_REACHED when no scan is left', async () => {
    repository.take.mockResolvedValue(false);

    await expect(
      service.reserve(userId, { sample: false }, now),
    ).rejects.toMatchObject({
      status: HttpStatus.TOO_MANY_REQUESTS,
      response: { code: 'SCAN_LIMIT_REACHED' },
    });
  });

  it('takes a free sample scan for a sample, and no scan of the week', async () => {
    repository.takeSample.mockResolvedValue(true);

    await expect(
      service.reserve(userId, { sample: true }, now),
    ).resolves.toEqual({ type: 'sample', userId });

    expect(repository.takeSample).toHaveBeenCalledWith(
      userId,
      SAMPLE_SCAN_LIMIT,
    );
    expect(repository.take).not.toHaveBeenCalled();
  });

  // An app that marks every upload as a sample gets two free scans, not more.
  it('counts a sample as a normal scan when the free samples are used', async () => {
    repository.takeSample.mockResolvedValue(false);

    await expect(
      service.reserve(userId, { sample: true }, now),
    ).resolves.toMatchObject({ type: 'weekly' });

    expect(repository.take).toHaveBeenCalledTimes(1);
  });

  it('gives a scan back to the week of its ticket', async () => {
    const ticket = { type: 'weekly', userId, weekStart } as const;

    await service.release(ticket, 'no_result');
    expect(repository.giveBack).toHaveBeenLastCalledWith(
      userId,
      weekStart,
      false,
    );

    await service.release(ticket, 'server_error');
    expect(repository.giveBack).toHaveBeenLastCalledWith(
      userId,
      weekStart,
      true,
    );
  });

  it('gives a sample scan back, and nothing for a free ticket', async () => {
    await service.release({ type: 'sample', userId }, 'no_result');
    await service.release({ type: 'free' }, 'no_result');

    expect(repository.giveSampleBack).toHaveBeenCalledTimes(1);
    expect(repository.giveBack).not.toHaveBeenCalled();
  });

  it('answers the plan, the scans and the next Monday', async () => {
    repository.find.mockResolvedValue({ used: 2, aiCalls: 4 });

    await expect(service.usageOf(userId, now)).resolves.toEqual({
      plan: 'free',
      used: 2,
      limit: 3,
      resetsAt: '2026-10-19T00:00:00.000Z',
    });
    expect(repository.find).toHaveBeenCalledWith(userId, weekStart);
  });

  it('answers no scan used for a week with no row', async () => {
    repository.planOf.mockResolvedValue(Plan.PRO);
    repository.find.mockResolvedValue(null);

    await expect(service.usageOf(userId, now)).resolves.toMatchObject({
      plan: 'pro',
      used: 0,
      limit: 30,
    });
  });

  // The next scan is refused then, so the app must not show a scan as left.
  it('answers every scan used when the AI calls are used', async () => {
    repository.find.mockResolvedValue({ used: 1, aiCalls: 9 });

    await expect(service.usageOf(userId, now)).resolves.toMatchObject({
      used: 3,
      limit: 3,
    });
  });

  // The limit can be set lower while a week runs.
  it('never answers more scans used than the limit', async () => {
    repository.find.mockResolvedValue({ used: 5, aiCalls: 5 });

    await expect(service.usageOf(userId, now)).resolves.toMatchObject({
      used: 3,
    });
  });
});
