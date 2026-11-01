import type { INestApplication } from '@nestjs/common';
import { Test } from '@nestjs/testing';
import type { Server } from 'node:http';
import { gzipSync } from 'node:zlib';
import request from 'supertest';
import { AnalysisService } from '../src/analysis/analysis.service';
import { ImageStorageService } from '../src/analysis/image-storage.service';
import { AppModule } from '../src/app.module';
import { AuthTokensService } from '../src/auth/auth-tokens.service';
import { AuthService } from '../src/auth/auth.service';
import { FeedbackService } from '../src/feedback/feedback.service';
import { ItemService } from '../src/items/item.service';
import { PrismaService } from '../src/prisma/prisma.service';
import { REDIS_CLIENT } from '../src/redis/redis.module';
import { PlaySubscriptionService } from '../src/billing/play-subscription.service';
import { ScanUsageService } from '../src/usage/scan-usage.service';
import { configureApplication } from '../src/setup-application';
import { fakeRedisClient } from './support/fake-redis';

const userId = '0b8c6f0e-2c1d-4b8e-9d5e-1f2a3b4c5d6e';
const familyId = 'a3f1c2d4-2222-4a2b-8c3d-000000000002';
const id = '5d2f6a1c-7b3e-4c8d-9e0f-1a2b3c4d5e6f';

type Method = 'get' | 'post' | 'put' | 'patch' | 'delete';

const productRoutes: [Method, string][] = [
  ['post', '/api/analyses'],
  ['post', `/api/analyses/${id}/reservation`],
  ['post', `/api/analyses/${id}/selection`],
  ['post', `/api/analyses/${id}/kind`],
  ['post', `/api/analyses/${id}/finalize`],
  ['delete', `/api/analyses/${id}`],
  ['get', '/api/items'],
  ['get', `/api/items/${id}`],
  ['get', `/api/items/${id}/screenshot`],
  ['put', `/api/items/${id}/anki-note`],
  ['put', `/api/items/${id}/calendar-event`],
  ['delete', `/api/items/${id}`],
  ['get', '/api/me/usage'],
  ['patch', '/api/me'],
  ['post', '/api/feedback'],
  ['put', '/api/dev/plan'],
  ['post', '/api/billing/google/purchases'],
];

/**
 * HTTP wiring only: every product route needs an access token, and gives the
 * user of that token to the service. That a user cannot reach the rows of
 * another user is tested against PostgreSQL in analysis-persistence.
 */
describe('Product API ownership (e2e)', () => {
  let app: INestApplication;
  let httpServer: Server;
  let bearer: string;
  const analyses = {
    analyze: jest.fn(),
    reserve: jest.fn(),
    selectTerm: jest.fn(),
    switchKind: jest.fn(),
    finalize: jest.fn(),
    cancel: jest.fn(),
    // The cleanup job calls this when the application starts.
    purgeExpiredDrafts: jest.fn(),
  };
  const items = {
    list: jest.fn(),
    get: jest.fn(),
    getScreenshot: jest.fn(),
    linkAnkiNote: jest.fn(),
    linkCalendarEvent: jest.fn(),
    delete: jest.fn(),
  };
  const storage = { delete: jest.fn() };
  const usage = { usageOf: jest.fn(), setPlan: jest.fn() };
  const feedback = { send: jest.fn() };
  const auth = { updateProfile: jest.fn() };
  const billing = {
    register: jest.fn(),
    refresh: jest.fn(),
    dueForCheck: jest.fn(),
  };

  beforeAll(async () => {
    analyses.purgeExpiredDrafts.mockResolvedValue(0);
    const moduleFixture = await Test.createTestingModule({
      imports: [AppModule],
    })
      .overrideProvider(PrismaService)
      .useValue({
        $queryRaw: jest.fn(),
        $disconnect: jest.fn(),
        session: { deleteMany: jest.fn().mockResolvedValue({ count: 0 }) },
      })
      .overrideProvider(REDIS_CLIENT)
      .useValue(fakeRedisClient())
      .overrideProvider(AnalysisService)
      .useValue(analyses)
      .overrideProvider(ItemService)
      .useValue(items)
      .overrideProvider(ImageStorageService)
      .useValue(storage)
      .overrideProvider(ScanUsageService)
      .useValue(usage)
      .overrideProvider(FeedbackService)
      .useValue(feedback)
      .overrideProvider(AuthService)
      .useValue(auth)
      .overrideProvider(PlaySubscriptionService)
      .useValue(billing)
      .compile();

    app = moduleFixture.createNestApplication();
    configureApplication(app, 'test');
    await app.listen(0, '127.0.0.1');
    httpServer = app.getHttpServer() as Server;
    bearer = `Bearer ${app.get(AuthTokensService).signAccessToken(userId, familyId)}`;
  });

  afterAll(async () => {
    await app.close();
  });

  beforeEach(() => {
    jest.resetAllMocks();
  });

  function expectNoServiceCall(): void {
    for (const mock of [
      ...Object.values(analyses),
      ...Object.values(items),
      ...Object.values(usage),
      ...Object.values(feedback),
      ...Object.values(auth),
      billing.register,
    ]) {
      expect(mock).not.toHaveBeenCalled();
    }
  }

  describe.each(productRoutes)('%s %s', (method, path) => {
    it.each([
      ['no token', undefined],
      ['a malformed header', 'Token abc'],
      ['a forged token', 'Bearer eyJhbGciOiJIUzI1NiJ9.e30.forged'],
    ])('answers UNAUTHENTICATED for %s', async (_, header) => {
      const call = request(httpServer)[method](path);
      if (header) void call.set('Authorization', header);

      const response = await call.expect(401);

      expect(response.body).toEqual({
        code: 'UNAUTHENTICATED',
        message: 'Log in to continue.',
      });
      expectNoServiceCall();
    });
  });

  it('answers the usage of the user of the token', async () => {
    const body = {
      plan: 'free',
      used: 1,
      limit: 3,
      resetsAt: '2026-10-19T00:00:00.000Z',
    };
    usage.usageOf.mockResolvedValue(body);

    await request(httpServer)
      .get('/api/me/usage')
      .set('Authorization', bearer)
      .expect(200)
      .expect(body);

    expect(usage.usageOf).toHaveBeenCalledWith(userId);
  });

  it('gives the name and the feedback to the service with the user of the token', async () => {
    auth.updateProfile.mockResolvedValue({ id: userId, displayName: 'An' });

    await request(httpServer)
      .patch('/api/me')
      .set('Authorization', bearer)
      .send({ displayName: 'An' })
      .expect(200);
    await request(httpServer)
      .post('/api/feedback')
      .set('Authorization', bearer)
      .send({ message: 'Hello', category: 'bug' })
      .expect(204);

    expect(auth.updateProfile).toHaveBeenCalledWith(userId, {
      displayName: 'An',
    });
    expect(feedback.send).toHaveBeenCalledWith(userId, {
      message: 'Hello',
      category: 'bug',
    });
  });

  it('parses URL-encoded form values before passing them to the service', async () => {
    const body = { displayName: 'An & QA' };
    auth.updateProfile.mockResolvedValue({ id: userId, ...body });

    await request(httpServer)
      .patch('/api/me')
      .set('Authorization', bearer)
      .type('form')
      .send(body)
      .expect(200);

    expect(auth.updateProfile).toHaveBeenCalledWith(userId, body);
  });

  it('parses compressed JSON before passing it to the service', async () => {
    auth.updateProfile.mockResolvedValue({ id: userId, displayName: 'An' });
    const body = { displayName: 'An' };

    const call = request(httpServer)
      .patch('/api/me')
      .set('Authorization', bearer)
      .set('Content-Type', 'application/json')
      .set('Content-Encoding', 'gzip');
    // Write bytes directly so Superagent does not JSON-serialize the Buffer.
    call.write(gzipSync(JSON.stringify(body)));
    await call.expect(200);

    expect(auth.updateProfile).toHaveBeenCalledWith(userId, body);
  });

  it('rejects malformed JSON before calling the service', async () => {
    await request(httpServer)
      .patch('/api/me')
      .set('Authorization', bearer)
      .set('Content-Type', 'application/json')
      .send('{"displayName":')
      .expect(400);

    expectNoServiceCall();
  });

  it('gives the purchase to the service with the user of the token', async () => {
    billing.register.mockResolvedValue({ plan: 'pro' });

    await request(httpServer)
      .post('/api/billing/google/purchases')
      .set('Authorization', bearer)
      .send({ purchaseToken: 'token-1' })
      .expect(200)
      .expect({ plan: 'pro' });

    expect(billing.register).toHaveBeenCalledWith(userId, {
      purchaseToken: 'token-1',
    });
  });

  // `test/e2e-env.ts` does not set DEV_PLAN_SWITCH, like production.
  it('answers 404 for the plan switch when the setting is off', async () => {
    await request(httpServer)
      .put('/api/dev/plan')
      .set('Authorization', bearer)
      .send({ plan: 'pro' })
      .expect(404);

    expect(usage.setPlan).not.toHaveBeenCalled();
  });

  // The screenshot token alone was enough before. Now it is the second check.
  it('does not serve a screenshot for the screenshot token alone', async () => {
    await request(httpServer)
      .get(`/api/items/${id}/screenshot`)
      .set('x-remna-screenshot-token', 'a-valid-screenshot-token')
      .expect(401);

    expect(items.getScreenshot).not.toHaveBeenCalled();
  });

  describe('with an access token', () => {
    it('analyzes for the user of the token', async () => {
      analyses.analyze.mockResolvedValue({ outcome: 'draft' });

      await request(httpServer)
        .post('/api/analyses')
        .set('Authorization', bearer)
        .set('Idempotency-Key', id)
        .field('context', '{}')
        .attach('screenshot', Buffer.from('img'), 'shot.png')
        .expect(201);

      expect(analyses.analyze).toHaveBeenCalledWith(
        expect.objectContaining({
          userId,
          idempotencyKey: id,
          context: {},
          file: expect.objectContaining({
            buffer: Buffer.from('img'),
            mimetype: 'image/png',
            size: 3,
          }) as unknown,
        }),
      );
    });

    it('rejects a screenshot over 10 MB before calling the service', async () => {
      await request(httpServer)
        .post('/api/analyses')
        .set('Authorization', bearer)
        .set('Idempotency-Key', id)
        .field('context', '{}')
        .attach('screenshot', Buffer.alloc(10 * 1024 * 1024 + 1), 'shot.png')
        .expect(413);

      expectNoServiceCall();
    });

    it('rejects an unexpected multipart file field before calling the service', async () => {
      await request(httpServer)
        .post('/api/analyses')
        .set('Authorization', bearer)
        .set('Idempotency-Key', id)
        .field('context', '{}')
        .attach('other', Buffer.from('img'), 'shot.png')
        .expect(400);

      expectNoServiceCall();
    });

    it.each([
      ['reservation', analyses.reserve],
      ['selection', analyses.selectTerm],
      ['kind', analyses.switchKind],
      ['finalize', analyses.finalize],
    ])('sends %s for the user of the token', async (action, mock) => {
      mock.mockResolvedValue({});

      await request(httpServer)
        .post(`/api/analyses/${id}/${action}`)
        .set('Authorization', bearer)
        .send({ term: 'word' })
        .expect(201);

      expect(mock).toHaveBeenCalledWith(userId, id, { term: 'word' });
    });

    it('cancels a draft for the user of the token', async () => {
      analyses.cancel.mockResolvedValue(undefined);

      await request(httpServer)
        .delete(`/api/analyses/${id}`)
        .set('Authorization', bearer)
        .expect(204);

      expect(analyses.cancel).toHaveBeenCalledWith(userId, id);
    });

    it('lists and reads items for the user of the token', async () => {
      items.list.mockResolvedValue([]);
      items.get.mockResolvedValue({ outcome: 'existing_item' });

      await request(httpServer)
        .get('/api/items')
        .set('Authorization', bearer)
        .expect(200);
      await request(httpServer)
        .get(`/api/items/${id}`)
        .set('Authorization', bearer)
        .expect(200);

      expect(items.list).toHaveBeenCalledWith(userId);
      expect(items.get).toHaveBeenCalledWith(userId, id);
    });

    it('serves a screenshot with the access token and the screenshot token', async () => {
      items.getScreenshot.mockResolvedValue({
        bytes: Buffer.from('img'),
        mimeType: 'image/png',
      });

      const response = await request(httpServer)
        .get(`/api/items/${id}/screenshot`)
        .set('Authorization', bearer)
        .set('x-remna-screenshot-token', 'screenshot-token')
        .expect(200);

      expect(response.headers['cache-control']).toBe('private, no-store');
      expect(items.getScreenshot).toHaveBeenCalledWith(
        userId,
        id,
        'screenshot-token',
      );
    });

    it('links an Anki note for the user of the token, and answers no body', async () => {
      const response = await request(httpServer)
        .put(`/api/items/${id}/anki-note`)
        .set('Authorization', bearer)
        .send({ noteId: '1728610000000' })
        .expect(204);

      expect(response.body).toEqual({});
      expect(items.linkAnkiNote).toHaveBeenCalledWith(userId, id, {
        noteId: '1728610000000',
      });
    });

    it('links a calendar event for the user of the token, and answers no body', async () => {
      const response = await request(httpServer)
        .put(`/api/items/${id}/calendar-event`)
        .set('Authorization', bearer)
        .send({ eventId: '4021' })
        .expect(204);

      expect(response.body).toEqual({});
      expect(items.linkCalendarEvent).toHaveBeenCalledWith(userId, id, {
        eventId: '4021',
      });
    });

    it('deletes an item for the user of the token, then its file', async () => {
      items.delete.mockResolvedValue('shot.png');

      await request(httpServer)
        .delete(`/api/items/${id}`)
        .set('Authorization', bearer)
        .expect(204);

      expect(items.delete).toHaveBeenCalledWith(userId, id);
      expect(storage.delete).toHaveBeenCalledWith('shot.png');
    });

    // An item of another user: the service answers null, like a missing item.
    it("deletes no file when the item is not the caller's", async () => {
      items.delete.mockResolvedValue(null);

      await request(httpServer)
        .delete(`/api/items/${id}`)
        .set('Authorization', bearer)
        .expect(204);

      expect(storage.delete).not.toHaveBeenCalled();
    });
  });

  it('marks the product routes as bearer-protected in Swagger', async () => {
    const spec = await request(httpServer).get('/api/docs-json').expect(200);
    const paths = (
      spec.body as {
        paths: Record<string, Record<string, { security?: unknown }>>;
      }
    ).paths;

    expect(paths['/api/items'].get.security).toBeDefined();
    expect(paths['/api/analyses'].post.security).toBeDefined();
  });
});
