import type { ConfigService } from '@nestjs/config';
import { JwtService } from '@nestjs/jwt';
import type { AnalysisRepository } from '../analysis/analysis.repository';
import { Plan } from '../generated/prisma/client';
import type { ImageStorageService } from '../analysis/image-storage.service';
import { AuthApiException, authErrors } from './auth-api.exception';
import type { AuthCodeService } from './auth-code.service';
import { AuthHasher } from './auth-hasher';
import type { AuthRateLimiter } from './auth-rate-limiter.service';
import { AuthTokensService } from './auth-tokens.service';
import {
  type AuthRepository,
  type SessionRecord,
  UniqueConstraintError,
  type UserRecord,
} from './auth.repository';
import { AuthService } from './auth.service';
import type { GoogleIdTokenVerifier } from './google-id-token.verifier';
import type { PasswordService } from './password.service';

const client = {
  deviceId: '1b4e28ba-2fa1-41d2-883f-0e9a1b2c3d4e',
  ip: '203.0.113.7',
};
const email = 'an@example.com';

function user(overrides: Partial<UserRecord> = {}): UserRecord {
  return {
    id: '0b8c6f0e-2c1d-4b8e-9d5e-1f2a3b4c5d6e',
    email,
    emailVerifiedAt: new Date('2026-09-20T00:00:00.000Z'),
    passwordHash: '$argon2id$stored',
    googleSub: null,
    createdAt: new Date('2026-09-20T00:00:00.000Z'),
    updatedAt: new Date('2026-09-20T00:00:00.000Z'),
    displayName: null,
    plan: Plan.FREE,
    sampleScansUsed: 0,
    ...overrides,
  };
}

function session(overrides: Partial<SessionRecord> = {}): SessionRecord {
  return {
    id: 'a3f1c2d4-1111-4a2b-8c3d-000000000001',
    userId: user().id,
    familyId: 'a3f1c2d4-2222-4a2b-8c3d-000000000002',
    refreshTokenHash: 'hash',
    deviceId: client.deviceId,
    createdAt: new Date(),
    expiresAt: new Date(Date.now() + 60_000),
    revokedAt: null,
    ...overrides,
  };
}

function codeOf(error: unknown): string | undefined {
  return error instanceof AuthApiException ? error.code : undefined;
}

describe(AuthService.name, () => {
  const repository = {
    findUserByEmail: jest.fn(),
    findUserByGoogleSub: jest.fn(),
    findUserById: jest.fn(),
    createPasswordUser: jest.fn(),
    createGoogleUser: jest.fn(),
    linkGoogle: jest.fn(),
    setPasswordAndRevokeSessions: jest.fn(),
    createSession: jest.fn(),
    findSessionByHash: jest.fn(),
    revokeFamily: jest.fn(),
    rotateSession: jest.fn(),
    deleteUser: jest.fn(),
    updateDisplayName: jest.fn(),
  };
  const passwords = {
    validate: jest.fn(),
    hash: jest.fn(),
    verify: jest.fn(),
    verifyDummy: jest.fn(),
  };
  const codes = {
    issueCode: jest.fn(),
    consumeCode: jest.fn(),
    savePendingSignUp: jest.fn(),
    takePendingSignUp: jest.fn(),
    deleteEverythingFor: jest.fn(),
  };
  const limits = {
    consume: jest.fn(),
    assertLoginAllowed: jest.fn(),
    recordLoginFailure: jest.fn(),
    resetLoginFailures: jest.fn(),
    assertDailyEmailAvailable: jest.fn(),
    consumeDailyEmail: jest.fn(),
  };
  const emails = { sendCode: jest.fn() };
  const google = { verify: jest.fn() };
  const productData = { screenshotKeysOf: jest.fn() };
  const screenshots = { delete: jest.fn() };

  const config = {
    getOrThrow: () => 'hmac-secret-for-tests-0123456789abcdef',
  } as unknown as ConfigService;
  const tokens = new AuthTokensService(
    new JwtService({
      secret: 'jwt-secret-for-tests-0123456789abcdef',
      signOptions: { expiresIn: 900 },
    }),
  );
  const hasher = new AuthHasher(config);

  const service = new AuthService(
    repository as unknown as AuthRepository,
    tokens,
    passwords as unknown as PasswordService,
    codes as unknown as AuthCodeService,
    hasher,
    limits as unknown as AuthRateLimiter,
    emails,
    google as unknown as GoogleIdTokenVerifier,
    productData as unknown as AnalysisRepository,
    screenshots as unknown as ImageStorageService,
  );

  beforeEach(() => {
    jest.resetAllMocks();
    passwords.validate.mockImplementation((password: string) =>
      Promise.resolve(password),
    );
    passwords.hash.mockResolvedValue('$argon2id$new');
    passwords.verifyDummy.mockResolvedValue(false);
    codes.issueCode.mockResolvedValue('123456');
    repository.createSession.mockResolvedValue(undefined);
  });

  describe('checkEmail', () => {
    it.each([
      [null, 'signup'],
      [user(), 'password'],
      [user({ passwordHash: null, googleSub: 'google-1' }), 'google'],
    ])('answers the next screen for %o', async (found, next) => {
      repository.findUserByEmail.mockResolvedValue(found);

      await expect(service.checkEmail({ email, ...client })).resolves.toEqual({
        next,
      });
      expect(limits.consume).toHaveBeenCalledWith([
        ['check-ip', client.ip],
        ['check-device', client.deviceId],
      ]);
    });
  });

  describe('signUp', () => {
    it('saves a pending sign-up and sends a code', async () => {
      repository.findUserByEmail.mockResolvedValue(null);

      await expect(
        service.signUp({ email, password: 'long password', ...client }),
      ).resolves.toEqual({ resendAfterSeconds: 60 });

      expect(codes.savePendingSignUp).toHaveBeenCalledWith(
        email,
        '$argon2id$new',
      );
      expect(codes.issueCode).toHaveBeenCalledWith('signup', email);
      expect(limits.consumeDailyEmail).toHaveBeenCalled();
      // No language in the request: an older app gets English.
      expect(emails.sendCode).toHaveBeenCalledWith({
        to: email,
        purpose: 'signup',
        code: '123456',
        language: 'en',
      });
      expect(repository.createPasswordUser).not.toHaveBeenCalled();
    });

    it('sends the code in the language of the request', async () => {
      repository.findUserByEmail.mockResolvedValue(null);

      await service.signUp({
        email,
        password: 'long password',
        language: 'vi',
        ...client,
      });

      expect(emails.sendCode).toHaveBeenCalledWith(
        expect.objectContaining({ purpose: 'signup', language: 'vi' }),
      );
    });

    it('does not count the per-email send limits for a weak password', async () => {
      passwords.validate.mockRejectedValue(
        authErrors.weakPassword('password', 'Use at least 8 characters.'),
      );

      const error: unknown = await service
        .signUp({ email, password: 'short', ...client })
        .catch((caught: unknown) => caught);

      expect(codeOf(error)).toBe('WEAK_PASSWORD');
      expect(limits.consume).toHaveBeenCalledTimes(1);
      expect(limits.consume).toHaveBeenCalledWith([['send-ip', client.ip]]);
      expect(emails.sendCode).not.toHaveBeenCalled();
    });

    it('rejects an email that already has an account', async () => {
      repository.findUserByEmail.mockResolvedValue(user());

      const error: unknown = await service
        .signUp({ email, password: 'long password', ...client })
        .catch((caught: unknown) => caught);

      expect(codeOf(error)).toBe('EMAIL_TAKEN');
      expect(codes.savePendingSignUp).not.toHaveBeenCalled();
    });
  });

  describe('verifySignUp', () => {
    it('creates the user only after a correct code', async () => {
      codes.consumeCode.mockResolvedValue(true);
      codes.takePendingSignUp.mockResolvedValue({ passwordHash: '$hash' });
      repository.findUserByEmail.mockResolvedValue(null);
      repository.createPasswordUser.mockResolvedValue(user());

      const result = await service.verifySignUp({
        email,
        code: '123456',
        ...client,
      });

      expect(repository.createPasswordUser).toHaveBeenCalledWith(
        email,
        '$hash',
      );
      expect(result.user).toEqual({
        id: user().id,
        email,
        hasPassword: true,
        hasGoogle: false,
        displayName: null,
      });
      expect(tokens.verifyAccessToken(result.accessToken)?.userId).toBe(
        user().id,
      );
      expect(repository.createSession).toHaveBeenCalledWith(
        expect.objectContaining({
          userId: user().id,
          deviceId: client.deviceId,
          refreshTokenHash: tokens.hashRefreshToken(result.refreshToken),
        }),
      );
    });

    it.each([
      ['a wrong code', false, { passwordHash: '$hash' }],
      ['an expired sign-up', true, null],
    ])('rejects %s', async (_, codeOk, pending) => {
      codes.consumeCode.mockResolvedValue(codeOk);
      codes.takePendingSignUp.mockResolvedValue(pending);

      const error: unknown = await service
        .verifySignUp({ email, code: '123456', ...client })
        .catch((caught: unknown) => caught);

      expect(codeOf(error)).toBe('INVALID_CODE');
      expect(repository.createPasswordUser).not.toHaveBeenCalled();
    });

    it('answers EMAIL_TAKEN when another request created the user first', async () => {
      codes.consumeCode.mockResolvedValue(true);
      codes.takePendingSignUp.mockResolvedValue({ passwordHash: '$hash' });
      repository.findUserByEmail.mockResolvedValue(null);
      repository.createPasswordUser.mockRejectedValue(
        new UniqueConstraintError(),
      );

      const error: unknown = await service
        .verifySignUp({ email, code: '123456', ...client })
        .catch((caught: unknown) => caught);

      expect(codeOf(error)).toBe('EMAIL_TAKEN');
    });
  });

  describe('logIn', () => {
    it.each([
      ['an unknown email', null],
      ['a Google-only account', user({ passwordHash: null })],
    ])(
      'answers INVALID_CREDENTIALS for %s after a dummy check',
      async (_, found) => {
        repository.findUserByEmail.mockResolvedValue(found);

        const error: unknown = await service
          .logIn({ email, password: 'long password', ...client })
          .catch((caught: unknown) => caught);

        expect(codeOf(error)).toBe('INVALID_CREDENTIALS');
        expect(passwords.verifyDummy).toHaveBeenCalled();
        expect(limits.recordLoginFailure).toHaveBeenCalledWith(
          hasher.emailKey(email),
        );
      },
    );

    it('counts a wrong password as a failure', async () => {
      repository.findUserByEmail.mockResolvedValue(user());
      passwords.verify.mockResolvedValue(false);

      const error: unknown = await service
        .logIn({ email, password: 'wrong password', ...client })
        .catch((caught: unknown) => caught);

      expect(codeOf(error)).toBe('INVALID_CREDENTIALS');
      expect(limits.recordLoginFailure).toHaveBeenCalled();
      expect(repository.createSession).not.toHaveBeenCalled();
    });

    it('resets the failures and starts a session on success', async () => {
      repository.findUserByEmail.mockResolvedValue(user());
      passwords.verify.mockResolvedValue(true);

      await service.logIn({ email, password: 'long password', ...client });

      expect(limits.resetLoginFailures).toHaveBeenCalledWith(
        hasher.emailKey(email),
      );
      expect(repository.createSession).toHaveBeenCalled();
    });

    it('stops before the password check while the email is blocked', async () => {
      limits.assertLoginAllowed.mockRejectedValue(authErrors.rateLimited(900));

      const error: unknown = await service
        .logIn({ email, password: 'long password', ...client })
        .catch((caught: unknown) => caught);

      expect(codeOf(error)).toBe('RATE_LIMITED');
      expect(passwords.verify).not.toHaveBeenCalled();
    });
  });

  describe('requestCode', () => {
    it('answers the same way without sending for an unknown email', async () => {
      repository.findUserByEmail.mockResolvedValue(null);

      await expect(
        service.requestCode({ email, purpose: 'login', ...client }),
      ).resolves.toEqual({ resendAfterSeconds: 60 });

      expect(limits.consume).toHaveBeenCalledWith([
        ['send-cooldown', hasher.emailKey(email)],
        ['send-email', hasher.emailKey(email)],
      ]);
      expect(emails.sendCode).not.toHaveBeenCalled();
      expect(limits.consumeDailyEmail).not.toHaveBeenCalled();
    });

    it('sends the code for an existing account', async () => {
      repository.findUserByEmail.mockResolvedValue(user());

      await service.requestCode({
        email,
        purpose: 'password_reset',
        ...client,
      });

      expect(codes.issueCode).toHaveBeenCalledWith('password_reset', email);
      expect(emails.sendCode).toHaveBeenCalledWith({
        to: email,
        purpose: 'password_reset',
        code: '123456',
        language: 'en',
      });
    });

    it('sends the code in the language of the request', async () => {
      repository.findUserByEmail.mockResolvedValue(user());

      await service.requestCode({
        email,
        purpose: 'login',
        language: 'vi',
        ...client,
      });

      expect(emails.sendCode).toHaveBeenCalledWith({
        to: email,
        purpose: 'login',
        code: '123456',
        language: 'vi',
      });
    });
  });

  describe('resetPassword', () => {
    it('checks the password before it uses a code try', async () => {
      passwords.validate.mockRejectedValue(
        authErrors.weakPassword('newPassword', 'Use at least 8 characters.'),
      );

      const error: unknown = await service
        .resetPassword({ email, code: '123456', newPassword: 'x', ...client })
        .catch((caught: unknown) => caught);

      expect(codeOf(error)).toBe('WEAK_PASSWORD');
      expect(codes.consumeCode).not.toHaveBeenCalled();
    });

    it('saves the password, revokes old sessions and starts a new one', async () => {
      codes.consumeCode.mockResolvedValue(true);
      repository.findUserByEmail.mockResolvedValue(user());
      repository.setPasswordAndRevokeSessions.mockResolvedValue(user());

      await service.resetPassword({
        email,
        code: '123456',
        newPassword: 'a new long password',
        ...client,
      });

      expect(repository.setPasswordAndRevokeSessions).toHaveBeenCalledWith(
        user().id,
        '$argon2id$new',
      );
      expect(limits.resetLoginFailures).toHaveBeenCalled();
      expect(repository.createSession).toHaveBeenCalled();
    });
  });

  describe('signInWithGoogle', () => {
    beforeEach(() => {
      google.verify.mockResolvedValue({
        sub: 'google-1',
        email: 'An@Example.com',
      });
    });

    it('uses the account already linked to the Google account', async () => {
      repository.findUserByGoogleSub.mockResolvedValue(
        user({ googleSub: 'google-1' }),
      );

      const result = await service.signInWithGoogle({
        idToken: 'token',
        ...client,
      });

      expect(result.isNewUser).toBe(false);
      expect(repository.linkGoogle).not.toHaveBeenCalled();
    });

    it('links a password account with the same email', async () => {
      repository.findUserByGoogleSub.mockResolvedValue(null);
      repository.findUserByEmail.mockResolvedValue(user());
      repository.linkGoogle.mockResolvedValue(user({ googleSub: 'google-1' }));

      const result = await service.signInWithGoogle({
        idToken: 'token',
        ...client,
      });

      expect(repository.findUserByEmail).toHaveBeenCalledWith(email);
      expect(repository.linkGoogle).toHaveBeenCalledWith(user().id, 'google-1');
      expect(result).toMatchObject({
        isNewUser: false,
        user: { hasPassword: true, hasGoogle: true },
      });
    });

    it('creates a new account', async () => {
      repository.findUserByGoogleSub.mockResolvedValue(null);
      repository.findUserByEmail.mockResolvedValue(null);
      repository.createGoogleUser.mockResolvedValue(
        user({ passwordHash: null, googleSub: 'google-1' }),
      );

      const result = await service.signInWithGoogle({
        idToken: 'token',
        ...client,
      });

      expect(repository.createGoogleUser).toHaveBeenCalledWith(
        email,
        'google-1',
      );
      expect(result.isNewUser).toBe(true);
    });

    it('refuses an email that belongs to another Google account', async () => {
      repository.findUserByGoogleSub.mockResolvedValue(null);
      repository.findUserByEmail.mockResolvedValue(
        user({ googleSub: 'google-2' }),
      );

      const error: unknown = await service
        .signInWithGoogle({ idToken: 'token', ...client })
        .catch((caught: unknown) => caught);

      expect(codeOf(error)).toBe('EMAIL_TAKEN');
    });
  });

  describe('refresh', () => {
    it('rotates the token and keeps the family', async () => {
      const current = session();
      repository.findSessionByHash.mockResolvedValue(current);
      repository.rotateSession.mockResolvedValue(user());

      const result = await service.refresh({
        refreshToken: 'old-token',
        ...client,
      });

      expect(repository.findSessionByHash).toHaveBeenCalledWith(
        tokens.hashRefreshToken('old-token'),
      );
      expect(repository.rotateSession).toHaveBeenCalledWith(current, {
        refreshTokenHash: tokens.hashRefreshToken(result.refreshToken),
        expiresAt: expect.any(Date) as Date,
      });
      expect(tokens.verifyAccessToken(result.accessToken)?.familyId).toBe(
        current.familyId,
      );
    });

    it('revokes the whole family when an old token comes back', async () => {
      repository.findSessionByHash.mockResolvedValue(
        session({ revokedAt: new Date() }),
      );

      const error: unknown = await service
        .refresh({ refreshToken: 'old-token', ...client })
        .catch((caught: unknown) => caught);

      expect(codeOf(error)).toBe('INVALID_REFRESH_TOKEN');
      expect(repository.revokeFamily).toHaveBeenCalledWith(session().familyId);
      expect(repository.rotateSession).not.toHaveBeenCalled();
    });

    it('treats a lost race as reuse', async () => {
      repository.findSessionByHash.mockResolvedValue(session());
      repository.rotateSession.mockResolvedValue(null);

      const error: unknown = await service
        .refresh({ refreshToken: 'old-token', ...client })
        .catch((caught: unknown) => caught);

      expect(codeOf(error)).toBe('INVALID_REFRESH_TOKEN');
      expect(repository.revokeFamily).toHaveBeenCalled();
    });

    it('rejects an expired session', async () => {
      repository.findSessionByHash.mockResolvedValue(
        session({ expiresAt: new Date(Date.now() - 1) }),
      );

      const error: unknown = await service
        .refresh({ refreshToken: 'old-token', ...client })
        .catch((caught: unknown) => caught);

      expect(codeOf(error)).toBe('INVALID_REFRESH_TOKEN');
      expect(repository.revokeFamily).not.toHaveBeenCalled();
    });
  });

  describe('logOut', () => {
    it('is idempotent for an unknown token', async () => {
      repository.findSessionByHash.mockResolvedValue(null);

      await expect(
        service.logOut({ refreshToken: 'gone', ...client }),
      ).resolves.toBeUndefined();
      expect(repository.revokeFamily).not.toHaveBeenCalled();
    });

    it('still revokes the session while Redis is down', async () => {
      limits.consume.mockRejectedValue(authErrors.authUnavailable());
      repository.findSessionByHash.mockResolvedValue(session());

      await service.logOut({ refreshToken: 'token', ...client });

      expect(repository.revokeFamily).toHaveBeenCalledWith(session().familyId);
    });

    it('keeps the rate limit when Redis is up', async () => {
      limits.consume.mockRejectedValue(authErrors.rateLimited(30));

      const error: unknown = await service
        .logOut({ refreshToken: 'token', ...client })
        .catch((caught: unknown) => caught);

      expect(codeOf(error)).toBe('RATE_LIMITED');
      expect(repository.findSessionByHash).not.toHaveBeenCalled();
    });
  });

  describe('updateProfile', () => {
    it('stores the trimmed name and answers the account', async () => {
      repository.updateDisplayName.mockResolvedValue(
        user({ displayName: 'An' }),
      );

      await expect(
        service.updateProfile(user().id, { displayName: '  An ' }),
      ).resolves.toMatchObject({ email, displayName: 'An' });

      expect(repository.updateDisplayName).toHaveBeenCalledWith(
        user().id,
        'An',
      );
    });

    it('removes the name for null', async () => {
      repository.updateDisplayName.mockResolvedValue(user());

      await expect(
        service.updateProfile(user().id, { displayName: null }),
      ).resolves.toMatchObject({ displayName: null });

      expect(repository.updateDisplayName).toHaveBeenCalledWith(
        user().id,
        null,
      );
    });

    it.each([
      ['no body', undefined],
      ['an empty name', { displayName: '  ' }],
      ['a name of 51 characters', { displayName: 'a'.repeat(51) }],
      ['a name that is not text', { displayName: 5 }],
    ])('answers INVALID_DISPLAY_NAME for %s', async (_name, body) => {
      await expect(
        service.updateProfile(user().id, body),
      ).rejects.toMatchObject({
        code: 'INVALID_DISPLAY_NAME',
        details: { fieldErrors: { displayName: expect.any(String) as string } },
      });
      expect(repository.updateDisplayName).not.toHaveBeenCalled();
    });

    it('answers UNAUTHENTICATED when the user is gone', async () => {
      repository.updateDisplayName.mockResolvedValue(null);

      await expect(
        service.updateProfile(user().id, { displayName: 'An' }),
      ).rejects.toMatchObject({ code: 'UNAUTHENTICATED' });
    });
  });

  describe('deleteAccount', () => {
    beforeEach(() => {
      productData.screenshotKeysOf.mockResolvedValue([]);
      screenshots.delete.mockResolvedValue(undefined);
    });

    it('deletes the user and the Redis keys of the email', async () => {
      repository.findUserById.mockResolvedValue(user());

      await service.deleteAccount(user().id);

      expect(repository.deleteUser).toHaveBeenCalledWith(user().id);
      expect(codes.deleteEverythingFor).toHaveBeenCalledWith(email);
    });

    // The rows go with the user in PostgreSQL. The files are only on disk.
    it('deletes the screenshot files of the user after the rows', async () => {
      repository.findUserById.mockResolvedValue(user());
      const order: string[] = [];
      productData.screenshotKeysOf.mockImplementation(() => {
        order.push('read keys');
        return Promise.resolve(['one.png', 'two.jpg']);
      });
      repository.deleteUser.mockImplementation(() => {
        order.push('delete user');
        return Promise.resolve();
      });
      screenshots.delete.mockImplementation((key: string) => {
        order.push(`delete ${key}`);
        return Promise.resolve();
      });

      await service.deleteAccount(user().id);

      expect(productData.screenshotKeysOf).toHaveBeenCalledWith(user().id);
      expect(order).toEqual([
        'read keys',
        'delete user',
        'delete one.png',
        'delete two.jpg',
      ]);
    });

    it('still deletes the other files when one file cannot be deleted', async () => {
      repository.findUserById.mockResolvedValue(user());
      productData.screenshotKeysOf.mockResolvedValue(['one.png', 'two.jpg']);
      screenshots.delete.mockRejectedValueOnce(new Error('disk'));

      await expect(service.deleteAccount(user().id)).resolves.toBeUndefined();

      expect(screenshots.delete).toHaveBeenCalledWith('two.jpg');
      expect(repository.deleteUser).toHaveBeenCalled();
    });

    it('deletes no file when the user is already gone', async () => {
      repository.findUserById.mockResolvedValue(null);

      await service.deleteAccount(user().id).catch(() => undefined);

      expect(productData.screenshotKeysOf).not.toHaveBeenCalled();
      expect(screenshots.delete).not.toHaveBeenCalled();
    });

    it('still deletes the user when Redis is down', async () => {
      repository.findUserById.mockResolvedValue(user());
      codes.deleteEverythingFor.mockRejectedValue(authErrors.authUnavailable());

      await expect(service.deleteAccount(user().id)).resolves.toBeUndefined();
      expect(repository.deleteUser).toHaveBeenCalled();
    });

    it('answers UNAUTHENTICATED for a user that is already gone', async () => {
      repository.findUserById.mockResolvedValue(null);

      const error: unknown = await service
        .deleteAccount(user().id)
        .catch((caught: unknown) => caught);

      expect(codeOf(error)).toBe('UNAUTHENTICATED');
    });
  });
});
