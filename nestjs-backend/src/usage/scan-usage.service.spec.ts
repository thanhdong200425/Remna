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
    takeSampleAiCall: jest.fn(),
    giveSampleAiCallBack: jest.fn(),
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
    repository.takeSampleAiCall.mockResolvedValue(true);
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
    ).resolves.toEqual({ type: 'sample', userId, weekStart });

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

  it('returns the free sample slot after no result, but keeps the AI call', async () => {
    await service.release({ type: 'sample', userId, weekStart }, 'no_result');

    expect(repository.giveSampleBack).toHaveBeenCalledTimes(1);
    expect(repository.giveBack).not.toHaveBeenCalled();
    expect(repository.giveSampleAiCallBack).not.toHaveBeenCalled();
  });

  it('returns both sample budgets after a server error, to the original week', async () => {
    await service.release(
      { type: 'sample', userId, weekStart },
      'server_error',
    );

    expect(repository.giveSampleBack).toHaveBeenCalledWith(userId);
    expect(repository.giveSampleAiCallBack).toHaveBeenCalledWith(
      userId,
      weekStart,
    );
    expect(repository.giveBack).not.toHaveBeenCalled();
  });

  it('refuses a sample before taking any scan when the sample AI limit is reached', async () => {
    repository.takeSampleAiCall.mockResolvedValue(false);

    await expect(
      service.reserve(userId, { sample: true }, now),
    ).rejects.toMatchObject({
      status: 429,
      response: { code: 'SAMPLE_LIMIT_REACHED' },
    });

    expect(repository.takeSampleAiCall).toHaveBeenCalledWith(
      userId,
      weekStart,
      3,
    );
    expect(repository.takeSample).not.toHaveBeenCalled();
    expect(repository.take).not.toHaveBeenCalled();
  });

  it('returns the sample AI reservation when the normal scan quota refuses a sample', async () => {
    repository.takeSample.mockResolvedValue(false);
    repository.take.mockResolvedValue(false);

    await expect(
      service.reserve(userId, { sample: true }, now),
    ).rejects.toMatchObject({
      response: { code: 'SCAN_LIMIT_REACHED' },
    });

    expect(repository.giveSampleAiCallBack).toHaveBeenCalledWith(
      userId,
      weekStart,
    );
  });

  it('returns both weekly reservations after a counted sample has a server error', async () => {
    repository.takeSample.mockResolvedValue(false);
    const ticket = await service.reserve(userId, { sample: true }, now);
    expect(ticket).toMatchObject({ type: 'weekly', sampleAiCall: true });

    await service.release(ticket, 'server_error');

    expect(repository.giveBack).toHaveBeenCalledWith(userId, weekStart, true);
    expect(repository.giveSampleAiCallBack).toHaveBeenCalledWith(
      userId,
      weekStart,
    );
  });

  it('counts a sample kind switch in the same AI budget without taking a scan', async () => {
    const ticket = await service.reserveSampleSwitch(userId, now);
    expect(ticket).toEqual({ type: 'sample_switch', userId, weekStart });
    expect(repository.takeSampleAiCall).toHaveBeenCalledWith(
      userId,
      weekStart,
      3,
    );
    expect(repository.takeSample).not.toHaveBeenCalled();
    expect(repository.take).not.toHaveBeenCalled();

    await service.release(ticket, 'no_result');
    expect(repository.giveSampleAiCallBack).not.toHaveBeenCalled();
    await service.release(ticket, 'server_error');
    expect(repository.giveSampleAiCallBack).toHaveBeenCalledWith(
      userId,
      weekStart,
    );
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
