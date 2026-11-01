import { INestApplication } from '@nestjs/common';
import { Test } from '@nestjs/testing';
import type { Server } from 'node:http';
import request from 'supertest';
import { AppModule } from '../src/app.module';
import { PrismaService } from '../src/prisma/prisma.service';
import { REDIS_CLIENT } from '../src/redis/redis.module';
import { configureApplication } from '../src/setup-application';
import { fakeRedisClient } from './support/fake-redis';

describe('Health API (e2e)', () => {
  let app: INestApplication;
  let httpServer: Server;
  const queryRaw = jest.fn();

  beforeAll(async () => {
    process.env.DATABASE_URL =
      'postgresql://remna:secret@127.0.0.1:5433/remna_test';
    process.env.NODE_ENV = 'test';
    process.env.PORT = '3001';

    const moduleFixture = await Test.createTestingModule({
      imports: [AppModule],
    })
      .overrideProvider(PrismaService)
      .useValue({ $queryRaw: queryRaw, $disconnect: jest.fn() })
      .overrideProvider(REDIS_CLIENT)
      .useValue(fakeRedisClient())
      .compile();

    app = moduleFixture.createNestApplication();
    configureApplication(app, 'test');
    await app.listen(0, '127.0.0.1');
    httpServer = app.getHttpServer() as Server;
  });

  afterAll(async () => {
    await app.close();
  });

  beforeEach(() => {
    queryRaw.mockReset();
  });

  it('reports process liveness as plain text', async () => {
    await request(httpServer)
      .get('/api/health/live')
      .expect('Content-Type', /text\/plain/)
      .expect(200)
      .expect('OK');
  });

  it('reports database readiness', async () => {
    queryRaw.mockResolvedValue([{ '?column?': 1 }]);

    await request(httpServer)
      .get('/api/health/ready')
      .expect('Content-Type', /text\/plain/)
      .expect(200)
      .expect('READY');
  });

  it('reports database unavailability without leaking details', async () => {
    queryRaw.mockRejectedValue(new Error('private database detail'));

    const response = await request(httpServer)
      .get('/api/health/ready')
      .expect('Content-Type', /text\/plain/)
      .expect(503);

    expect(response.text).toBe('NOT_READY');
    expect(response.text).not.toContain('private database detail');
  });

  it('serves Swagger outside production', async () => {
    await request(httpServer).get('/api/docs').expect(200);
    const spec = await request(httpServer).get('/api/docs-json').expect(200);
    const document = JSON.stringify(spec.body as object);

    expect(document).toContain('multipart/form-data');
    expect(document).toContain('"format":"binary"');
    expect(document).toContain('Idempotency-Key');

    const yaml = await request(httpServer)
      .get('/api/docs-yaml')
      .expect('Content-Type', /text\/yaml/)
      .expect(200);
    expect(yaml.text).toContain('openapi:');
    expect(yaml.text).toContain('/api/analyses:');
    expect(yaml.text).toContain('multipart/form-data');
  });

  // The health routes are public. The product routes are not, and no setting
  // opens them: see product-ownership.e2e-spec.
  it('answers 401 on a product route without an access token', async () => {
    await request(httpServer).get('/api/items').expect(401);
    await request(httpServer).post('/api/analyses').expect(401);
  });

  it('does not serve Swagger in production', async () => {
    const moduleFixture = await Test.createTestingModule({
      imports: [AppModule],
    })
      .overrideProvider(PrismaService)
      .useValue({ $queryRaw: queryRaw, $disconnect: jest.fn() })
      .overrideProvider(REDIS_CLIENT)
      .useValue(fakeRedisClient())
      .compile();
    const productionApp = moduleFixture.createNestApplication();
    configureApplication(productionApp, 'production');
    await productionApp.listen(0, '127.0.0.1');
    const productionServer = productionApp.getHttpServer() as Server;

    try {
      await request(productionServer).get('/api/docs').expect(404);
      await request(productionServer).get('/api/docs-json').expect(404);
    } finally {
      await productionApp.close();
    }
  });
});
