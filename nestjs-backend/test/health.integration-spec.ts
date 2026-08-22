import { INestApplication } from '@nestjs/common';
import { Test } from '@nestjs/testing';
import type { Server } from 'node:http';
import request from 'supertest';
import { AppModule } from '../src/app.module';
import { PrismaService } from '../src/prisma/prisma.service';
import { configureApplication } from '../src/setup-application';

describe('PostgreSQL readiness (integration)', () => {
  let app: INestApplication;
  let httpServer: Server;
  let prisma: PrismaService;

  beforeAll(async () => {
    const moduleFixture = await Test.createTestingModule({
      imports: [AppModule],
    }).compile();

    app = moduleFixture.createNestApplication();
    configureApplication(app, 'test');
    await app.listen(0, '127.0.0.1');
    httpServer = app.getHttpServer() as Server;
    prisma = app.get(PrismaService);
  });

  afterAll(async () => {
    await app.close();
  });

  it('reports ready against the Compose PostgreSQL database', async () => {
    await expect(prisma.$queryRaw`SELECT 1`).resolves.toEqual([
      { '?column?': 1 },
    ]);

    await request(httpServer)
      .get('/api/health/ready')
      .expect('Content-Type', /text\/plain/)
      .expect(200)
      .expect('READY');
  });
});
