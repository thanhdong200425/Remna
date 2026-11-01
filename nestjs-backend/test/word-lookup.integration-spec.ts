import { randomUUID } from 'node:crypto';
import { once } from 'node:events';
import type { Server } from 'node:http';
import type { INestApplication } from '@nestjs/common';
import { Test } from '@nestjs/testing';
import type { Redis } from 'ioredis';
import request from 'supertest';
import { AppModule } from '../src/app.module';
import { LangChainAnalysisAgent } from '../src/analysis/analysis-agent.service';
import { AnalysisRepository } from '../src/analysis/analysis.repository';
import { AuthTokensService } from '../src/auth/auth-tokens.service';
import { RedisRateLimiterFactory } from '../src/auth/auth-rate-limiter.service';
import { AnalysisKind, Plan } from '../src/generated/prisma/client';
import { PrismaService } from '../src/prisma/prisma.service';
import { REDIS_CLIENT } from '../src/redis/redis.module';
import { weekStartOf } from '../src/usage/scan-usage.service';
import { WordLookupUsageService } from '../src/usage/word-lookup-usage.service';
import { UsageRepository } from '../src/usage/usage.repository';

const draft = {
  sourceSentence: 'A synthetic sentence for vocabulary testing.',
  candidates: [
    {
      term: 'synthetic',
      surfaceForm: 'synthetic',
      definition: 'Made artificially.',
      partOfSpeech: 'adjective',
      pronunciation: null,
      example: null,
      origin: 'detected',
    },
  ],
  selectedTerm: null,
};

/** Real HTTP, PostgreSQL and Redis; the AI provider is always mocked. */
describe('Word lookup limits (integration)', () => {
  let app: INestApplication;
  let http: Server;
  let prisma: PrismaService;
  let redis: Redis;
  let usage: WordLookupUsageService;
  let secondUsage: WordLookupUsageService;
  let repository: AnalysisRepository;
  const users: string[] = [];
  const agent = { defineTerm: jest.fn() };

  beforeAll(async () => {
    const fixture = await Test.createTestingModule({ imports: [AppModule] })
      .overrideProvider(LangChainAnalysisAgent)
      .useValue(agent)
      .compile();
    app = fixture.createNestApplication();
    app.setGlobalPrefix('api');
    await app.init();
    http = app.getHttpServer() as Server;
    prisma = app.get(PrismaService);
    redis = app.get<Redis>(REDIS_CLIENT);
    usage = app.get(WordLookupUsageService);
    secondUsage = new WordLookupUsageService(
      app.get(UsageRepository),
      new RedisRateLimiterFactory(redis),
    );
    repository = app.get(AnalysisRepository);
    if (redis.status !== 'ready') await once(redis, 'ready');
  });

  beforeEach(() => {
    agent.defineTerm.mockReset();
    agent.defineTerm.mockResolvedValue({
      found: false,
      term: null,
      surfaceForm: null,
      definition: null,
      partOfSpeech: null,
      pronunciation: null,
      example: null,
    });
  });

  afterAll(async () => {
    await prisma.user.deleteMany({ where: { id: { in: users } } });
    if (users.length)
      await redis.del(...users.map((user) => `rl:word-lookup:${user}`));
    await app.close();
  });

  async function user(plan: Plan = Plan.FREE) {
    const created = await prisma.user.create({
      data: {
        email: `${randomUUID()}@word-limit.test`,
        emailVerifiedAt: new Date(),
        plan,
      },
    });
    users.push(created.id);
    const tokens = app
      .get(AuthTokensService)
      .signAccessToken(created.id, randomUUID());
    return { id: created.id, bearer: `Bearer ${tokens}` };
  }

  async function analysis(userId: string, sample = false) {
    return repository.createAnalysis({
      userId,
      image: {
        bytes: Buffer.from('synthetic'),
        mimeType: 'image/png',
        byteSize: 9,
        width: 1,
        height: 1,
        sha256: randomUUID(),
      },
      storageKey: `${randomUUID()}.png`,
      accessTokenHash: randomUUID(),
      idempotencyKey: randomUUID(),
      kind: AnalysisKind.VOCABULARY,
      detectedKinds: [AnalysisKind.VOCABULARY],
      model: 'synthetic-test-model',
      attemptCount: 1,
      draft,
      expiresAt: new Date(Date.now() + 10 * 60_000),
      sample,
    });
  }

  function lookup(bearer: string, id: string, term: string) {
    return request(http)
      .post(`/api/analyses/${id}/selection`)
      .set('Authorization', bearer)
      .send({ term });
  }

  function row(userId: string, now = new Date()) {
    return prisma.scanUsage.findUnique({
      where: { userId_weekStart: { userId, weekStart: weekStartOf(now) } },
    });
  }

  it('counts three no-result responses across drafts and samples, while keeping existing words usable', async () => {
    const owner = await user();
    const first = await analysis(owner.id);
    const sample = await analysis(owner.id, true);
    for (const id of [first.id, sample.id, first.id]) {
      await lookup(owner.bearer, id, 'qqqq')
        .expect(422)
        .expect(({ body }) => {
          expect(body).toMatchObject({ code: 'TERM_NOT_DEFINABLE' });
        });
    }
    await lookup(owner.bearer, sample.id, 'another')
      .expect(429)
      .expect(({ body }) => {
        expect(body).toMatchObject({ code: 'WORD_LOOKUP_LIMIT_REACHED' });
      });
    await lookup(owner.bearer, first.id, ' SYNTHETIC ').expect(201);
    expect(agent.defineTerm).toHaveBeenCalledTimes(3);
    await expect(row(owner.id)).resolves.toMatchObject({
      wordLookupCalls: 3,
      used: 0,
      aiCalls: 0,
      sampleAiCalls: 0,
    });
    await expect(
      prisma.user.findUnique({ where: { id: owner.id } }),
    ).resolves.toMatchObject({ sampleScansUsed: 0 });
  });

  it('retains five failed provider attempts per minute and returns Retry-After on the sixth', async () => {
    const owner = await user();
    const current = await analysis(owner.id);
    agent.defineTerm.mockRejectedValue(new Error('Synthetic provider outage'));
    for (let index = 0; index < 5; index += 1)
      await lookup(owner.bearer, current.id, 'another').expect(502);
    const refused = await lookup(owner.bearer, current.id, 'another').expect(
      429,
    );
    expect(refused.body).toMatchObject({ code: 'RATE_LIMITED' });
    expect(Number(refused.headers['retry-after'])).toBeGreaterThan(0);
    expect(Number(refused.headers['retry-after'])).toBeLessThanOrEqual(60);
    expect(agent.defineTerm).toHaveBeenCalledTimes(5);
    await expect(row(owner.id)).resolves.toMatchObject({ wordLookupCalls: 0 });
    // Cached words still work when the minute budget is exhausted.
    await lookup(owner.bearer, current.id, 'synthetic').expect(201);
    const other = await user();
    const otherDraft = await analysis(other.id);
    await lookup(other.bearer, otherDraft.id, 'another').expect(502);
    expect(agent.defineTerm).toHaveBeenCalledTimes(6);
  });

  it('allows only three simultaneous weekly reservations, even across service instances', async () => {
    const owner = await user();
    const results = await Promise.allSettled(
      Array.from({ length: 10 }, (_, index) =>
        (index % 2 ? usage : secondUsage).reserve(owner.id),
      ),
    );
    expect(
      results.filter((result) => result.status === 'fulfilled'),
    ).toHaveLength(3);
    for (const result of results) {
      if (result.status === 'rejected')
        expect(result.reason).toMatchObject({
          response: { code: 'WORD_LOOKUP_LIMIT_REACHED' },
        });
    }
    await expect(row(owner.id)).resolves.toMatchObject({ wordLookupCalls: 3 });
  });

  it('gives Pro 30 weekly lookups', async () => {
    const owner = await user(Plan.PRO);
    for (let index = 0; index < 30; index += 1) {
      // Simulate a new minute without waiting; keep the real PostgreSQL weekly counter.
      if (index % 5 === 0) await redis.del(`rl:word-lookup:${owner.id}`);
      await usage.reserve(owner.id);
    }
    await expect(usage.reserve(owner.id)).rejects.toMatchObject({
      response: { code: 'WORD_LOOKUP_LIMIT_REACHED' },
    });
    await expect(row(owner.id)).resolves.toMatchObject({
      wordLookupCalls: 30,
      used: 0,
      aiCalls: 0,
    });
  });

  it('allows only five concurrent minute attempts across service instances', async () => {
    const owner = await user(Plan.PRO);
    const results = await Promise.allSettled(
      Array.from({ length: 10 }, (_, index) =>
        (index % 2 ? usage : secondUsage).reserve(owner.id),
      ),
    );
    expect(
      results.filter((result) => result.status === 'fulfilled'),
    ).toHaveLength(5);
    for (const result of results) {
      if (result.status === 'rejected')
        expect(result.reason).toMatchObject({
          response: { code: 'RATE_LIMITED' },
        });
    }
    await expect(row(owner.id)).resolves.toMatchObject({ wordLookupCalls: 5 });
  });

  it('resets the week on Monday UTC and refunds a late failure to its original week', async () => {
    const owner = await user();
    const sunday = new Date('2026-11-01T23:59:59Z');
    const monday = new Date('2026-11-02T00:00:00Z');
    const ticket = await usage.reserve(owner.id, sunday);
    await usage.reserve(owner.id, sunday);
    await usage.reserve(owner.id, sunday);
    await expect(usage.reserve(owner.id, sunday)).rejects.toMatchObject({
      status: 429,
    });
    await usage.reserve(owner.id, monday);
    await usage.release(ticket);
    await expect(row(owner.id, sunday)).resolves.toMatchObject({
      wordLookupCalls: 2,
    });
    await expect(row(owner.id, monday)).resolves.toMatchObject({
      wordLookupCalls: 1,
    });
  });

  it('keeps ownership checks ahead of quota and AI calls', async () => {
    const owner = await user();
    const other = await user();
    const current = await analysis(owner.id);
    await lookup(other.bearer, current.id, 'another').expect(404);
    expect(agent.defineTerm).not.toHaveBeenCalled();
    await expect(row(other.id)).resolves.toBeNull();
  });
});
