import type { INestApplication } from '@nestjs/common';
import { Test } from '@nestjs/testing';
import type { Server } from 'node:http';
import request from 'supertest';
import { AppModule } from '../src/app.module';
import { authErrors } from '../src/auth/auth-api.exception';
import { AuthTokensService } from '../src/auth/auth-tokens.service';
import { AuthService } from '../src/auth/auth.service';
import { PrismaService } from '../src/prisma/prisma.service';
import { REDIS_CLIENT } from '../src/redis/redis.module';
import { configureApplication } from '../src/setup-application';
import { fakeRedisClient } from './support/fake-redis';

const deviceId = '1b4e28ba-2fa1-41d2-883f-0e9a1b2c3d4e';
const userId = '0b8c6f0e-2c1d-4b8e-9d5e-1f2a3b4c5d6e';
const familyId = 'a3f1c2d4-2222-4a2b-8c3d-000000000002';
const sessionBody = {
  accessToken: 'access',
  accessTokenExpiresIn: 900,
  refreshToken: 'refresh',
  refreshTokenExpiresIn: 5_184_000,
  user: {
    id: userId,
    email: 'an@example.com',
    hasPassword: true,
    hasGoogle: false,
  },
};

/**
 * HTTP wiring only: routes, status codes, validation, headers and the guard.
 * The flows run against real PostgreSQL and Redis in auth.integration-spec.
 */
describe('Auth API (e2e)', () => {
  let app: INestApplication;
  let httpServer: Server;
  let tokens: AuthTokensService;
  const auth = {
    checkEmail: jest.fn(),
    signUp: jest.fn(),
    verifySignUp: jest.fn(),
    logIn: jest.fn(),
    requestCode: jest.fn(),
    logInWithCode: jest.fn(),
    resetPassword: jest.fn(),
    signInWithGoogle: jest.fn(),
    refresh: jest.fn(),
    logOut: jest.fn(),
    getAccount: jest.fn(),
    deleteAccount: jest.fn(),
  };

  beforeAll(async () => {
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
      .overrideProvider(AuthService)
      .useValue(auth)
      .compile();

    app = moduleFixture.createNestApplication();
    configureApplication(app, 'test');
    await app.listen(0, '127.0.0.1');
    httpServer = app.getHttpServer() as Server;
    tokens = app.get(AuthTokensService);
  });

  afterAll(async () => {
    await app.close();
  });

  beforeEach(() => {
    jest.resetAllMocks();
  });

  function post(path: string, body: object) {
    return request(httpServer)
      .post(`/api/auth/${path}`)
      .set('X-Remna-Device-Id', deviceId)
      .send(body);
  }

  it.each([
    ['email/check', 'checkEmail', { email: 'an@example.com' }, 200],
    [
      'signup',
      'signUp',
      { email: 'an@example.com', password: 'long password' },
      202,
    ],
    [
      'signup/verify',
      'verifySignUp',
      { email: 'an@example.com', code: '123456' },
      201,
    ],
    [
      'login',
      'logIn',
      { email: 'an@example.com', password: 'long password' },
      200,
    ],
    ['code', 'requestCode', { email: 'an@example.com', purpose: 'login' }, 202],
    [
      'code/login',
      'logInWithCode',
      { email: 'an@example.com', code: '123456' },
      200,
    ],
    [
      'password/reset',
      'resetPassword',
      { email: 'an@example.com', code: '123456', newPassword: 'long password' },
      200,
    ],
    ['google', 'signInWithGoogle', { idToken: 'google-id-token' }, 200],
    ['refresh', 'refresh', { refreshToken: 'refresh' }, 200],
    ['logout', 'logOut', { refreshToken: 'refresh' }, 204],
  ] as const)(
    'POST /api/auth/%s answers %#',
    async (path, method, body, status) => {
      auth[method].mockResolvedValue(status === 204 ? undefined : sessionBody);

      await post(path, body).expect(status);

      expect(auth[method]).toHaveBeenCalledWith(
        expect.objectContaining({
          ...body,
          deviceId,
          ip: expect.any(String) as string,
        }),
      );
    },
  );

  it('normalizes the email before the service sees it', async () => {
    auth.checkEmail.mockResolvedValue({ next: 'signup' });

    await post('email/check', { email: '  An@Example.COM ' })
      .expect(200)
      .expect({ next: 'signup' });

    expect(auth.checkEmail).toHaveBeenCalledWith(
      expect.objectContaining({ email: 'an@example.com' }),
    );
  });

  it.each([
    [
      'signup',
      'signUp',
      { email: 'an@example.com', password: 'long password' },
    ],
    ['code', 'requestCode', { email: 'an@example.com', purpose: 'login' }],
  ] as const)(
    'POST /api/auth/%s passes the email language, English by default',
    async (path, method, body) => {
      auth[method].mockResolvedValue({ resendAfterSeconds: 60 });

      await post(path, body).expect(202);
      await post(path, { ...body, language: 'vi' }).expect(202);

      expect(auth[method]).toHaveBeenNthCalledWith(
        1,
        expect.objectContaining({ language: 'en' }),
      );
      expect(auth[method]).toHaveBeenNthCalledWith(
        2,
        expect.objectContaining({ language: 'vi' }),
      );
    },
  );

  it.each([
    ['signup', { email: 'an@example.com', password: 'long password' }],
    ['code', { email: 'an@example.com', purpose: 'login' }],
  ] as const)(
    'POST /api/auth/%s rejects an unknown language',
    async (path, body) => {
      const response = await post(path, { ...body, language: 'fr' }).expect(
        400,
      );

      expect(response.body).toEqual({
        code: 'INVALID_AUTH_REQUEST',
        message: 'The request is invalid.',
        fieldErrors: { language: 'Use "en" or "vi".' },
      });
      expect(auth.signUp).not.toHaveBeenCalled();
      expect(auth.requestCode).not.toHaveBeenCalled();
    },
  );

  it('answers INVALID_AUTH_REQUEST with every invalid field', async () => {
    const response = await request(httpServer)
      .post('/api/auth/signup/verify')
      .send({ email: 'nope', code: '12' })
      .expect(400);

    expect(response.body).toEqual({
      code: 'INVALID_AUTH_REQUEST',
      message: 'The request is invalid.',
      fieldErrors: {
        email: 'Enter a valid email address.',
        code: 'Enter the 6-digit code.',
        'x-remna-device-id': 'Send a UUID device id.',
      },
    });
    expect(auth.verifySignUp).not.toHaveBeenCalled();
  });

  it('sends Retry-After with RATE_LIMITED', async () => {
    auth.logIn.mockRejectedValue(authErrors.rateLimited(42));

    const response = await post('login', {
      email: 'an@example.com',
      password: 'long password',
    }).expect(429);

    expect(response.headers['retry-after']).toBe('42');
    expect(response.body).toEqual({
      code: 'RATE_LIMITED',
      message: 'Too many attempts. Try again later.',
    });
  });

  it('answers 503 AUTH_UNAVAILABLE without a Retry-After header', async () => {
    auth.checkEmail.mockRejectedValue(authErrors.authUnavailable());

    const response = await post('email/check', {
      email: 'an@example.com',
    }).expect(503);

    expect(response.headers['retry-after']).toBeUndefined();
    expect(response.body).toMatchObject({ code: 'AUTH_UNAVAILABLE' });
  });

  describe('/api/me', () => {
    it.each([
      ['no token', undefined],
      ['a malformed header', 'Token abc'],
      ['a forged token', 'Bearer eyJhbGciOiJIUzI1NiJ9.e30.forged'],
    ])('answers UNAUTHENTICATED for %s', async (_, header) => {
      const call = request(httpServer).get('/api/me');
      if (header) void call.set('Authorization', header);

      const response = await call.expect(401);

      expect(response.body).toEqual({
        code: 'UNAUTHENTICATED',
        message: 'Log in to continue.',
      });
      expect(auth.getAccount).not.toHaveBeenCalled();
    });

    it('reads the account of the token', async () => {
      auth.getAccount.mockResolvedValue(sessionBody.user);

      await request(httpServer)
        .get('/api/me')
        .set(
          'Authorization',
          `Bearer ${tokens.signAccessToken(userId, familyId)}`,
        )
        .expect(200)
        .expect(sessionBody.user);

      expect(auth.getAccount).toHaveBeenCalledWith(userId);
    });

    it('deletes the account of the token', async () => {
      auth.deleteAccount.mockResolvedValue(undefined);

      await request(httpServer)
        .delete('/api/me')
        .set(
          'Authorization',
          `Bearer ${tokens.signAccessToken(userId, familyId)}`,
        )
        .expect(204);

      expect(auth.deleteAccount).toHaveBeenCalledWith(userId);
    });
  });

  it('documents the auth routes in Swagger', async () => {
    const spec = await request(httpServer).get('/api/docs-json').expect(200);
    const document = JSON.stringify(spec.body as object);

    expect(document).toContain('/api/auth/email/check');
    expect(document).toContain('X-Remna-Device-Id');
    expect(document).toContain('/api/me');
  });
});
