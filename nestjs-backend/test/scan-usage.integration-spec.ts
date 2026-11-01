import { randomUUID } from 'node:crypto';
import { ConfigModule } from '@nestjs/config';
import { Test } from '@nestjs/testing';
import { validateEnvironment } from '../src/config/environment';
import { FeedbackService } from '../src/feedback/feedback.service';
import { PrismaModule } from '../src/prisma/prisma.module';
import { PrismaService } from '../src/prisma/prisma.service';
import { ScanUsageService } from '../src/usage/scan-usage.service';
import { UsageRepository } from '../src/usage/usage.repository';

// A Wednesday. Its week starts on Monday 2026-10-12.
const now = new Date('2026-10-14T09:30:00.000Z');
const weekStart = new Date('2026-10-12T00:00:00.000Z');

/** The SQL of the scan limit against PostgreSQL: the unit tests cannot check it. */
describe('Scan usage (integration)', () => {
  let prisma: PrismaService;
  let usage: ScanUsageService;
  let feedback: FeedbackService;
  const userIds: string[] = [];

  async function createUser(): Promise<string> {
    const user = await prisma.user.create({
      data: {
        email: `${randomUUID()}@usage.test`,
        emailVerifiedAt: new Date(),
      },
    });
    userIds.push(user.id);
    return user.id;
  }

  function row(userId: string) {
    return prisma.scanUsage.findUnique({
      where: { userId_weekStart: { userId, weekStart } },
      select: { used: true, aiCalls: true },
    });
  }

  beforeAll(async () => {
    const moduleFixture = await Test.createTestingModule({
      imports: [
        ConfigModule.forRoot({ isGlobal: true, validate: validateEnvironment }),
        PrismaModule,
      ],
      providers: [ScanUsageService, UsageRepository, FeedbackService],
    }).compile();
    prisma = moduleFixture.get(PrismaService);
    usage = moduleFixture.get(ScanUsageService);
    feedback = moduleFixture.get(FeedbackService);
  });

  afterAll(async () => {
    await prisma.user.deleteMany({ where: { id: { in: userIds } } });
    await prisma.$disconnect();
  });

  it('gives exactly 3 scans to 10 requests at the same moment', async () => {
    const user = await createUser();

    const results = await Promise.allSettled(
      Array.from({ length: 10 }, () =>
        usage.reserve(user, { sample: false }, now),
      ),
    );

    expect(
      results.filter((result) => result.status === 'fulfilled'),
    ).toHaveLength(3);
    for (const result of results) {
      if (result.status === 'rejected') {
        expect(result.reason).toMatchObject({
          response: { code: 'SCAN_LIMIT_REACHED' },
        });
      }
    }
    await expect(row(user)).resolves.toEqual({ used: 3, aiCalls: 3 });
  });

  it('gives a scan with no result back, and stops at 9 AI calls', async () => {
    const user = await createUser();

    // 9 unreadable pictures: each takes a scan and gives it back.
    for (let call = 0; call < 9; call += 1) {
      const ticket = await usage.reserve(user, { sample: false }, now);
      await usage.release(ticket, 'no_result');
    }

    await expect(row(user)).resolves.toEqual({ used: 0, aiCalls: 9 });
    await expect(
      usage.reserve(user, { sample: false }, now),
    ).rejects.toMatchObject({ response: { code: 'SCAN_LIMIT_REACHED' } });
    await expect(usage.usageOf(user, now)).resolves.toMatchObject({
      used: 3,
      limit: 3,
    });
  });

  it('gives the scan and the AI call back after a server error', async () => {
    const user = await createUser();

    const ticket = await usage.reserve(user, { sample: false }, now);
    await usage.release(ticket, 'server_error');

    await expect(row(user)).resolves.toEqual({ used: 0, aiCalls: 0 });
  });

  it('starts a new count in the next week, and gives a scan back to its own week', async () => {
    const user = await createUser();
    const nextWeek = new Date('2026-10-19T00:00:00.000Z');

    const ticket = await usage.reserve(user, { sample: false }, now);
    await usage.reserve(user, { sample: false }, now);
    await usage.reserve(user, { sample: false }, now);
    await usage.reserve(user, { sample: false }, nextWeek);
    // The AI call of the first ticket ends after Monday 00:00.
    await usage.release(ticket, 'no_result');

    await expect(row(user)).resolves.toEqual({ used: 2, aiCalls: 3 });
    await expect(usage.usageOf(user, nextWeek)).resolves.toEqual({
      plan: 'free',
      used: 1,
      limit: 3,
      resetsAt: '2026-10-26T00:00:00.000Z',
    });
  });

  it('gives a Pro user 30 scans', async () => {
    const user = await createUser();
    await usage.setPlan(user, 'pro');

    for (let scan = 0; scan < 30; scan += 1) {
      await usage.reserve(user, { sample: false }, now);
    }

    await expect(
      usage.reserve(user, { sample: false }, now),
    ).rejects.toMatchObject({ response: { code: 'SCAN_LIMIT_REACHED' } });
    await expect(usage.usageOf(user, now)).resolves.toMatchObject({
      plan: 'pro',
      used: 30,
      limit: 30,
    });
  });

  it('gives two free sample scans for one account, at the same moment too', async () => {
    const user = await createUser();

    const tickets = await Promise.all(
      Array.from({ length: 3 }, () =>
        usage.reserve(user, { sample: true }, now),
      ),
    );

    expect(tickets.filter((ticket) => ticket.type === 'sample')).toHaveLength(
      2,
    );
    await expect(row(user)).resolves.toEqual({ used: 1, aiCalls: 1 });
  });

  it('stops unsuccessful sample responses at three without consuming free successful samples', async () => {
    const user = await createUser();
    for (let call = 0; call < 3; call += 1) {
      const ticket = await usage.reserve(user, { sample: true }, now);
      expect(ticket.type).toBe('sample');
      await usage.release(ticket, 'no_result');
    }

    await expect(
      usage.reserve(user, { sample: true }, now),
    ).rejects.toMatchObject({
      response: { code: 'SAMPLE_LIMIT_REACHED' },
    });
    await expect(
      prisma.user.findUnique({
        where: { id: user },
        select: { sampleScansUsed: true },
      }),
    ).resolves.toEqual({ sampleScansUsed: 0 });
    await expect(row(user)).resolves.toEqual({ used: 0, aiCalls: 0 });
    // The sample budget is independent: own screenshots can still use normal scans.
    await expect(
      usage.reserve(user, { sample: false }, now),
    ).resolves.toMatchObject({ type: 'weekly' });
    await expect(usage.usageOf(user, now)).resolves.toMatchObject({
      used: 1,
      limit: 3,
    });

    await expect(
      usage.reserve(
        user,
        { sample: true },
        new Date('2026-10-19T00:00:00.000Z'),
      ),
    ).resolves.toMatchObject({ type: 'sample' });
  });

  it('gives the sample AI reservation back only for server errors, to its own week', async () => {
    const user = await createUser();
    const ticket = await usage.reserve(user, { sample: true }, now);
    const nextWeek = new Date('2026-10-19T00:00:00.000Z');
    await usage.reserveSampleSwitch(user, nextWeek);
    await usage.release(ticket, 'server_error');

    await expect(
      prisma.scanUsage.findUnique({
        where: { userId_weekStart: { userId: user, weekStart } },
        select: { sampleAiCalls: true },
      }),
    ).resolves.toEqual({ sampleAiCalls: 0 });
    await expect(
      prisma.scanUsage.findUnique({
        where: { userId_weekStart: { userId: user, weekStart: nextWeek } },
        select: { sampleAiCalls: true },
      }),
    ).resolves.toEqual({ sampleAiCalls: 1 });
    await expect(
      prisma.user.findUnique({
        where: { id: user },
        select: { sampleScansUsed: true },
      }),
    ).resolves.toEqual({ sampleScansUsed: 0 });
  });

  it('gives only three sample AI reservations to ten simultaneous requests', async () => {
    const user = await createUser();
    const results = await Promise.allSettled(
      Array.from({ length: 10 }, () =>
        usage.reserve(user, { sample: true }, now),
      ),
    );
    expect(
      results.filter((result) => result.status === 'fulfilled'),
    ).toHaveLength(3);
    for (const result of results) {
      if (result.status === 'rejected')
        expect(result.reason).toMatchObject({
          response: { code: 'SAMPLE_LIMIT_REACHED' },
        });
    }
    await expect(
      prisma.scanUsage.findUnique({
        where: { userId_weekStart: { userId: user, weekStart } },
        select: { sampleAiCalls: true },
      }),
    ).resolves.toEqual({ sampleAiCalls: 3 });
  });

  it('shares the sample AI budget with kind switches without counting normal scans', async () => {
    const user = await createUser();
    await usage.reserve(user, { sample: true }, now);
    await usage.reserveSampleSwitch(user, now);
    const ticket = await usage.reserveSampleSwitch(user, now);
    await usage.release(ticket, 'no_result');

    await expect(usage.reserveSampleSwitch(user, now)).rejects.toMatchObject({
      response: { code: 'SAMPLE_LIMIT_REACHED' },
    });
    await expect(row(user)).resolves.toEqual({ used: 0, aiCalls: 0 });
    await expect(
      prisma.user.findUnique({
        where: { id: user },
        select: { sampleScansUsed: true },
      }),
    ).resolves.toEqual({ sampleScansUsed: 1 });
  });

  it('counts scans of one user only', async () => {
    const user = await createUser();
    const other = await createUser();

    await usage.reserve(user, { sample: false }, now);

    await expect(usage.usageOf(other, now)).resolves.toMatchObject({
      used: 0,
    });
  });

  it.each([
    ['bug', 'BUG'],
    ['enhancement', 'ENHANCEMENT'],
    ['other', 'OTHER'],
    [undefined, 'OTHER'],
  ])(
    'persists feedback category %s in PostgreSQL',
    async (category, stored) => {
      const user = await createUser();
      await feedback.send(user, { message: 'Hello', category });

      await expect(
        prisma.feedback.findFirstOrThrow({
          where: { userId: user },
          select: { message: true, category: true },
        }),
      ).resolves.toEqual({ message: 'Hello', category: stored });
    },
  );

  // What `DELETE /me` relies on for the two new tables.
  it('deletes the scan counts and the feedback of a user with the user', async () => {
    const user = await createUser();
    await usage.reserve(user, { sample: false }, now);
    await feedback.send(user, { message: 'Hello' });

    await prisma.user.delete({ where: { id: user } });

    await expect(
      prisma.scanUsage.count({ where: { userId: user } }),
    ).resolves.toBe(0);
    await expect(
      prisma.feedback.count({ where: { userId: user } }),
    ).resolves.toBe(0);
  });

  it('stores 5 messages of a user in 24 hours, and refuses the 6th', async () => {
    const user = await createUser();

    for (let message = 0; message < 5; message += 1) {
      await feedback.send(user, { message: `Message ${message}` });
    }

    await expect(
      feedback.send(user, { message: 'One more' }),
    ).rejects.toMatchObject({ code: 'RATE_LIMITED' });
    await expect(
      prisma.feedback.count({ where: { userId: user } }),
    ).resolves.toBe(5);
  });
});
