import { Injectable } from '@nestjs/common';
import * as argon2 from 'argon2';
import { authErrors } from './auth-api.exception';
import { BreachedPasswordChecker } from './breached-password.checker';

export const PASSWORD_MIN_LENGTH = 8;
export const PASSWORD_MAX_LENGTH = 128;

// OWASP minimum for argon2id. The PHC string stores these, so they can change
// later without breaking old hashes.
const HASH_OPTIONS = {
  type: argon2.argon2id,
  memoryCost: 19_456,
  timeCost: 2,
  parallelism: 1,
} as const;

@Injectable()
export class PasswordService {
  private dummyHash?: Promise<string>;

  constructor(private readonly breached: BreachedPasswordChecker) {}

  /**
   * Returns the NFKC-normalized password, or throws WEAK_PASSWORD with the
   * message under `field`. No composition rules: length, not-the-email, and
   * not breached.
   */
  async validate(
    password: string,
    email: string,
    field: 'password' | 'newPassword',
  ): Promise<string> {
    const normalized = password.normalize('NFKC');
    // Code points, so an emoji counts as one character.
    const length = [...normalized].length;

    if (length < PASSWORD_MIN_LENGTH) {
      throw authErrors.weakPassword(field, 'Use at least 8 characters.');
    }
    if (length > PASSWORD_MAX_LENGTH) {
      throw authErrors.weakPassword(field, 'Use at most 128 characters.');
    }
    if (normalized.toLowerCase() === email.toLowerCase()) {
      throw authErrors.weakPassword(
        field,
        "Your password can't be your email.",
      );
    }
    if (await this.breached.isBreached(normalized)) {
      throw authErrors.weakPassword(
        field,
        'This password appeared in a data breach. Choose a different one.',
      );
    }
    return normalized;
  }

  /** Expects the value `validate` returned. */
  hash(normalizedPassword: string): Promise<string> {
    return argon2.hash(normalizedPassword, HASH_OPTIONS);
  }

  async verify(hash: string, password: string): Promise<boolean> {
    try {
      return await argon2.verify(hash, password.normalize('NFKC'));
    } catch {
      return false;
    }
  }

  /**
   * Spends the same time as a real check, so a login for an unknown email or
   * a Google-only account answers as slowly as a wrong password.
   */
  async verifyDummy(password: string): Promise<false> {
    this.dummyHash ??= argon2.hash('remna-dummy-password', HASH_OPTIONS);
    await this.verify(await this.dummyHash, password);
    return false;
  }
}
