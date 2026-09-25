import { AuthApiException } from './auth-api.exception';
import type { BreachedPasswordChecker } from './breached-password.checker';
import { PasswordService } from './password.service';

describe(PasswordService.name, () => {
  const breached = { isBreached: jest.fn() };
  const service = new PasswordService(
    breached as unknown as BreachedPasswordChecker,
  );
  const email = 'an@example.com';

  beforeEach(() => {
    breached.isBreached.mockReset().mockResolvedValue(false);
  });

  async function failure(
    password: string,
    field: 'password' | 'newPassword' = 'password',
  ) {
    const error: unknown = await service
      .validate(password, email, field)
      .catch((caught: unknown) => caught);
    if (!(error instanceof AuthApiException)) throw new Error('no failure');
    return { code: error.code, fieldErrors: error.details.fieldErrors };
  }

  it('accepts 8 characters and returns the NFKC form', async () => {
    // U+FF21 (fullwidth A) becomes a plain "A" under NFKC.
    await expect(
      service.validate('Ａbcdefgh', email, 'password'),
    ).resolves.toBe('Abcdefgh');
  });

  it('counts an emoji as one character', async () => {
    await expect(failure('😀😀😀😀😀😀😀')).resolves.toEqual({
      code: 'WEAK_PASSWORD',
      fieldErrors: { password: 'Use at least 8 characters.' },
    });
  });

  it('allows spaces and has no composition rules', async () => {
    await expect(
      service.validate('all lower case words', email, 'password'),
    ).resolves.toBe('all lower case words');
  });

  it('rejects more than 128 characters', async () => {
    await expect(failure('a'.repeat(129))).resolves.toMatchObject({
      fieldErrors: { password: 'Use at most 128 characters.' },
    });
  });

  it('rejects the email as the password, in any case', async () => {
    await expect(failure('AN@example.COM', 'newPassword')).resolves.toEqual({
      code: 'WEAK_PASSWORD',
      fieldErrors: { newPassword: "Your password can't be your email." },
    });
  });

  it('rejects a breached password', async () => {
    breached.isBreached.mockResolvedValue(true);

    await expect(failure('password123')).resolves.toMatchObject({
      fieldErrors: {
        password:
          'This password appeared in a data breach. Choose a different one.',
      },
    });
  });

  it('hashes with argon2id and verifies the NFKC form', async () => {
    const hash = await service.hash('Abcdefgh');

    expect(hash.startsWith('$argon2id$v=19$m=19456,p=1,t=2$')).toBe(true);
    await expect(service.verify(hash, 'Ａbcdefgh')).resolves.toBe(true);
    await expect(service.verify(hash, 'abcdefgh')).resolves.toBe(false);
    await expect(service.verify('not-a-hash', 'Abcdefgh')).resolves.toBe(false);
  });

  it('always fails the dummy check', async () => {
    await expect(service.verifyDummy('remna-dummy-password')).resolves.toBe(
      false,
    );
  });
});
