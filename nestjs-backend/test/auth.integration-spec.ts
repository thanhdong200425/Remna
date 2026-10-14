import { randomUUID } from 'node:crypto';
import { once } from 'node:events';
import type { Server } from 'node:http';
import type { INestApplication } from '@nestjs/common';
import { Test } from '@nestjs/testing';
import type { Redis } from 'ioredis';
import request from 'supertest';
import { AppModule } from '../src/app.module';
import { authErrors } from '../src/auth/auth-api.exception';
import type { CodePurpose } from '../src/auth/auth.schemas';
import { BreachedPasswordChecker } from '../src/auth/breached-password.checker';
import { type CodeEmail, EmailSender } from '../src/auth/email-sender';
import {
  type GoogleIdentity,
  GoogleIdTokenVerifier,
} from '../src/auth/google-id-token.verifier';
import { PrismaService } from '../src/prisma/prisma.service';
import { REDIS_CLIENT } from '../src/redis/redis.module';

type Session = {
  accessToken: string;
  refreshToken: string;
  user: { id: string; hasPassword: boolean; hasGoogle: boolean };
  isNewUser?: boolean;
};

/**
 * Real PostgreSQL and Redis (logical database 15, see integration-env.ts).
 * Only the outside services are fake: email delivery, Have I Been Pwned and
 * Google token checks.
 */
describe('Auth flows (integration)', () => {
  const runId = randomUUID().slice(0, 8);
  const email = (name: string) => `it-${runId}-${name}@example.com`;
  const deviceId = randomUUID();
  const password = 'a long unique passphrase 42';
  const sent: CodeEmail[] = [];
  const googleTokens = new Map<string, GoogleIdentity>();

  let app: INestApplication;
  let http: Server;
  let prisma: PrismaService;
  let redis: Redis;

  beforeAll(async () => {
    const moduleFixture = await Test.createTestingModule({
      imports: [AppModule],
    })
      .overrideProvider(EmailSender)
      .useValue({
        sendCode: (message: CodeEmail) => {
          sent.push(message);
          return Promise.resolve();
        },
      })
      .overrideProvider(BreachedPasswordChecker)
      .useValue({
        isBreached: (value: string) =>
          Promise.resolve(value === 'breached password 1'),
      })
      .overrideProvider(GoogleIdTokenVerifier)
      .useValue({
        verify: (idToken: string) => {
          const identity = googleTokens.get(idToken);
          return identity
            ? Promise.resolve(identity)
            : Promise.reject(authErrors.googleTokenInvalid());
        },
      })
      .compile();

    app = moduleFixture.createNestApplication();
    app.setGlobalPrefix('api');
    await app.init();
    http = app.getHttpServer() as Server;
    prisma = app.get(PrismaService);
    redis = app.get<Redis>(REDIS_CLIENT);
    if (redis.status !== 'ready') await once(redis, 'ready');
    await redis.flushdb();
  });

  afterAll(async () => {
    await prisma.user.deleteMany({
      where: { email: { startsWith: `it-${runId}-` } },
    });
    await redis.flushdb();
    await app.close();
  });

  function post(path: string, body: object) {
    return request(http)
      .post(`/api/auth/${path}`)
      .set('X-Remna-Device-Id', deviceId)
      .send(body);
  }

  function lastCode(to: string, purpose: CodePurpose): string {
    const message = sent.findLast(
      (entry) => entry.to === to && entry.purpose === purpose,
    );
    if (!message) throw new Error(`No ${purpose} code for ${to}`);
    return message.code;
  }

  /** The 60-second resend cooldown would otherwise slow the flows below. */
  async function clearSendCooldowns(): Promise<void> {
    const keys = await redis.keys('rl:send-cooldown:*');
    if (keys.length > 0) await redis.del(...keys);
  }

  async function signUp(address: string): Promise<Session> {
    await post('signup', { email: address, password }).expect(202);
    const response = await post('signup/verify', {
      email: address,
      code: lastCode(address, 'signup'),
    }).expect(201);
    return response.body as Session;
  }

  function me(session: Session) {
    return request(http)
      .get('/api/me')
      .set('Authorization', `Bearer ${session.accessToken}`);
  }

  describe('sign up and password login', () => {
    const address = email('ana');
    let firstSession: Session;

    it('creates the account only after the email code', async () => {
      await post('email/check', { email: address })
        .expect(200)
        .expect({ next: 'signup' });
      await post('signup', { email: address, password }).expect(202);

      const tooSoon = await post('signup', { email: address, password });
      expect(tooSoon.status).toBe(429);
      expect(Number(tooSoon.headers['retry-after'])).toBeGreaterThan(0);

      // Still pending, so the email has no account yet.
      await post('email/check', { email: address }).expect({ next: 'signup' });
      await post('signup/verify', { email: address, code: '000000' })
        .expect(400)
        .expect((response) => {
          expect(response.body).toMatchObject({ code: 'INVALID_CODE' });
        });

      const created = await post('signup/verify', {
        email: address,
        code: lastCode(address, 'signup'),
      }).expect(201);
      const session = created.body as Session;
      firstSession = session;

      await me(session)
        .expect(200)
        .expect((response) => {
          expect(response.body).toEqual({
            id: session.user.id,
            email: address,
            hasPassword: true,
            hasGoogle: false,
            displayName: null,
          });
        });
      // The name is stored, and every later answer for the account has it.
      await request(http)
        .patch('/api/me')
        .set('Authorization', `Bearer ${session.accessToken}`)
        .send({ displayName: ' Ana ' })
        .expect(200)
        .expect((response) => {
          expect(response.body).toMatchObject({ displayName: 'Ana' });
        });
      await me(session)
        .expect(200)
        .expect((response) => {
          expect(response.body).toMatchObject({ displayName: 'Ana' });
        });
      await post('email/check', { email: address }).expect({
        next: 'password',
      });
      await post('login', { email: address, password }).expect(200);
    });

    it('refuses a second account on the same email', async () => {
      await post('signup', { email: address, password })
        .expect(409)
        .expect((response) => {
          expect(response.body).toMatchObject({ code: 'EMAIL_TAKEN' });
        });
    });

    it('refuses a breached password', async () => {
      await post('signup', {
        email: email('breached'),
        password: 'breached password 1',
      })
        .expect(400)
        .expect((response) => {
          expect(response.body).toMatchObject({
            code: 'WEAK_PASSWORD',
            fieldErrors: {
              password:
                'This password appeared in a data breach. Choose a different one.',
            },
          });
        });
    });

    it('deletes a code after 5 wrong tries', async () => {
      const address2 = email('bao');
      await post('signup', { email: address2, password }).expect(202);
      const code = lastCode(address2, 'signup');
      const wrong = code === '111111' ? '222222' : '111111';

      for (let attempt = 1; attempt <= 5; attempt += 1) {
        await post('signup/verify', { email: address2, code: wrong }).expect(
          400,
        );
      }
      await post('signup/verify', { email: address2, code })
        .expect(400)
        .expect((response) => {
          expect(response.body).toMatchObject({ code: 'INVALID_CODE' });
        });
    });

    it('blocks password login for 15 minutes after 5 failures', async () => {
      for (let attempt = 1; attempt <= 5; attempt += 1) {
        await post('login', { email: address, password: 'wrong password 1' })
          .expect(401)
          .expect((response) => {
            expect(response.body).toMatchObject({
              code: 'INVALID_CREDENTIALS',
            });
          });
      }

      const blocked = await post('login', { email: address, password });
      expect(blocked.status).toBe(429);
      expect(Number(blocked.headers['retry-after'])).toBeGreaterThan(14 * 60);
    });

    it('resets the password, which revokes old sessions and lifts the block', async () => {
      await clearSendCooldowns();
      await post('code', { email: address, purpose: 'password_reset' }).expect(
        202,
      );
      const code = lastCode(address, 'password_reset');

      await post('password/reset', {
        email: address,
        code,
        newPassword: 'short',
      })
        .expect(400)
        .expect((response) => {
          expect(response.body).toMatchObject({
            code: 'WEAK_PASSWORD',
            fieldErrors: { newPassword: 'Use at least 8 characters.' },
          });
        });
      // The weak password did not use up the code.
      await post('password/reset', {
        email: address,
        code,
        newPassword: 'a brand new passphrase 7',
      }).expect(200);

      await post('refresh', {
        refreshToken: firstSession.refreshToken,
      }).expect(401);
      await post('login', {
        email: address,
        password: 'a brand new passphrase 7',
      }).expect(200);
    });
  });

  describe('sessions', () => {
    let session: Session;

    beforeAll(async () => {
      await clearSendCooldowns();
      session = await signUp(email('chi'));
    });

    it('rotates the refresh token and revokes the login on reuse', async () => {
      const rotated = await post('refresh', {
        refreshToken: session.refreshToken,
      }).expect(200);
      const next = rotated.body as Session;
      expect(next.refreshToken).not.toBe(session.refreshToken);
      await me(next).expect(200);

      await post('refresh', { refreshToken: session.refreshToken })
        .expect(401)
        .expect((response) => {
          expect(response.body).toMatchObject({
            code: 'INVALID_REFRESH_TOKEN',
          });
        });
      // The reuse revoked the whole family, including the newest token.
      await post('refresh', { refreshToken: next.refreshToken }).expect(401);
    });

    it('lets only one of two parallel refreshes win', async () => {
      await clearSendCooldowns();
      const fresh = await signUp(email('duy'));

      const results = await Promise.all([
        post('refresh', { refreshToken: fresh.refreshToken }),
        post('refresh', { refreshToken: fresh.refreshToken }),
      ]);

      expect(results.map((result) => result.status).sort()).toEqual([200, 401]);
    });

    it('logs out idempotently', async () => {
      await clearSendCooldowns();
      const fresh = await signUp(email('em'));

      await post('logout', { refreshToken: fresh.refreshToken }).expect(204);
      await post('logout', { refreshToken: fresh.refreshToken }).expect(204);
      await post('refresh', { refreshToken: fresh.refreshToken }).expect(401);
    });
  });

  describe('email code login', () => {
    it('logs in with a code', async () => {
      await clearSendCooldowns();
      const address = email('giang');
      await signUp(address);
      await clearSendCooldowns();

      await post('code', { email: address, purpose: 'login' })
        .expect(202)
        .expect({ resendAfterSeconds: 60 });
      await post('code/login', {
        email: address,
        code: lastCode(address, 'login'),
      }).expect(200);
    });

    it('answers the same way for an unknown email and sends nothing', async () => {
      const unknown = email('nobody');

      await post('code', { email: unknown, purpose: 'login' })
        .expect(202)
        .expect({ resendAfterSeconds: 60 });
      expect(sent.some((message) => message.to === unknown)).toBe(false);
      await post('code/login', { email: unknown, code: '123456' }).expect(400);
    });
  });

  describe('Google', () => {
    it('creates a Google-only account', async () => {
      const address = email('google-new');
      googleTokens.set('token-new', { sub: `sub-${runId}-1`, email: address });

      const response = await post('google', { idToken: 'token-new' }).expect(
        200,
      );
      expect(response.body).toMatchObject({
        isNewUser: true,
        user: { hasPassword: false, hasGoogle: true },
      });
      await post('email/check', { email: address }).expect({ next: 'google' });
      await post('login', { email: address, password }).expect(401);

      // Signing in again finds the same account.
      const again = await post('google', { idToken: 'token-new' }).expect(200);
      expect((again.body as Session).isNewUser).toBe(false);
    });

    it('links a password account with the same email', async () => {
      await clearSendCooldowns();
      const address = email('link');
      const passwordSession = await signUp(address);
      googleTokens.set('token-link', {
        sub: `sub-${runId}-2`,
        email: address.toUpperCase(),
      });

      const linked = await post('google', { idToken: 'token-link' }).expect(
        200,
      );
      expect(linked.body).toMatchObject({
        isNewUser: false,
        user: {
          id: passwordSession.user.id,
          hasPassword: true,
          hasGoogle: true,
        },
      });

      googleTokens.set('token-other', {
        sub: `sub-${runId}-3`,
        email: address,
      });
      await post('google', { idToken: 'token-other' })
        .expect(409)
        .expect((response) => {
          expect(response.body).toMatchObject({ code: 'EMAIL_TAKEN' });
        });
    });

    it('rejects a token that fails the checks', async () => {
      await post('google', { idToken: 'unknown' })
        .expect(401)
        .expect((response) => {
          expect(response.body).toMatchObject({
            code: 'GOOGLE_TOKEN_INVALID',
          });
        });
    });
  });

  describe('account deletion', () => {
    it('deletes the user and every session', async () => {
      await clearSendCooldowns();
      const address = email('xoa');
      const session = await signUp(address);

      await request(http)
        .delete('/api/me')
        .set('Authorization', `Bearer ${session.accessToken}`)
        .expect(204);

      await me(session).expect(401);
      await post('refresh', { refreshToken: session.refreshToken }).expect(401);
      await post('email/check', { email: address }).expect({ next: 'signup' });
      await expect(
        prisma.session.count({ where: { userId: session.user.id } }),
      ).resolves.toBe(0);
    });
  });
});
