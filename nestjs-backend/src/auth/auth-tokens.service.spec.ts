import { JwtService } from '@nestjs/jwt';
import { AuthTokensService } from './auth-tokens.service';

const secret = 'jwt-secret-for-tests-0123456789abcdef';
const options = {
  secret,
  signOptions: {
    algorithm: 'HS256' as const,
    expiresIn: 900,
    issuer: 'remna-api',
    audience: 'remna-android',
  },
  verifyOptions: {
    algorithms: ['HS256' as const],
    issuer: 'remna-api',
    audience: 'remna-android',
  },
};
const userId = '0b8c6f0e-2c1d-4b8e-9d5e-1f2a3b4c5d6e';
const familyId = 'a3f1c2d4-2222-4a2b-8c3d-000000000002';

describe(AuthTokensService.name, () => {
  const service = new AuthTokensService(new JwtService(options));

  it('signs and verifies an access token', () => {
    const token = service.signAccessToken(userId, familyId);

    expect(service.verifyAccessToken(token)).toEqual({ userId, familyId });
  });

  it('puts the contract claims in the token', () => {
    const payload = new JwtService().decode<Record<string, unknown>>(
      service.signAccessToken(userId, familyId),
    );

    expect(payload).toMatchObject({
      sub: userId,
      sid: familyId,
      iss: 'remna-api',
      aud: 'remna-android',
    });
    expect(Number(payload.exp) - Number(payload.iat)).toBe(900);
  });

  it.each([
    [
      'another secret',
      new JwtService({
        ...options,
        secret: 'another-secret-0123456789abcdefgh',
      }),
    ],
    [
      'another audience',
      new JwtService({
        ...options,
        signOptions: { ...options.signOptions, audience: 'someone-else' },
      }),
    ],
  ])('rejects a token signed with %s', (_, signer) => {
    const token = new AuthTokensService(signer).signAccessToken(
      userId,
      familyId,
    );

    expect(service.verifyAccessToken(token)).toBeNull();
  });

  it('rejects an expired token', () => {
    const token = new JwtService({ secret }).sign(
      {
        sid: familyId,
        iss: 'remna-api',
        aud: 'remna-android',
        exp: Math.floor(Date.now() / 1_000) - 1,
      },
      { subject: userId },
    );

    expect(service.verifyAccessToken(token)).toBeNull();
  });

  it('creates random refresh tokens and stores only their hash', () => {
    const first = service.newRefreshToken();
    const second = service.newRefreshToken();

    expect(first.token).toMatch(/^[A-Za-z0-9_-]{43}$/);
    expect(first.token).not.toBe(second.token);
    expect(first.hash).toBe(service.hashRefreshToken(first.token));
    expect(first.hash).toMatch(/^[0-9a-f]{64}$/);
  });
});
