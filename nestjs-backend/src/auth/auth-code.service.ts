import { randomInt } from 'node:crypto';
import { Inject, Injectable, Logger } from '@nestjs/common';
import type { Redis } from 'ioredis';
import { z } from 'zod';
import { REDIS_CLIENT } from '../redis/redis.module';
import { authErrors } from './auth-api.exception';
import { AuthHasher, hexHashesMatch } from './auth-hasher';
import type { CodePurpose } from './auth.schemas';

export const CODE_TTL_SECONDS = 10 * 60;
export const PENDING_SIGNUP_TTL_SECONDS = 30 * 60;
export const MAX_CODE_TRIES = 5;

const PURPOSES: CodePurpose[] = ['signup', 'login', 'password_reset'];

// Counts a wrong try and deletes the code on the last one. Returns -1 when
// the code is already gone. One script, so two parallel wrong tries cannot
// both slip under the limit, and a missing key is never re-created without a
// TTL by HINCRBY.
const RECORD_WRONG_TRY = `
if redis.call('EXISTS', KEYS[1]) == 0 then return -1 end
local tries = redis.call('HINCRBY', KEYS[1], 'tries', 1)
if tries >= tonumber(ARGV[1]) then redis.call('DEL', KEYS[1]) end
return tries`;

const pendingSignUpSchema = z.object({ passwordHash: z.string().min(1) });

export type PendingSignUp = z.infer<typeof pendingSignUpSchema>;

/**
 * Email codes and pending sign-ups in Redis. Only the newest code of a
 * purpose works, and it works once.
 */
@Injectable()
export class AuthCodeService {
  private readonly logger = new Logger(AuthCodeService.name);

  constructor(
    @Inject(REDIS_CLIENT) private readonly redis: Redis,
    private readonly hasher: AuthHasher,
  ) {}

  /** Replaces any older code of the same purpose and returns the new one. */
  async issueCode(purpose: CodePurpose, email: string): Promise<string> {
    const code = randomInt(0, 1_000_000).toString().padStart(6, '0');
    const key = this.codeKey(purpose, email);
    await this.run(async () =>
      assertTransactionSucceeded(
        await this.redis
          .multi()
          .del(key)
          .hset(key, {
            codeHash: this.hasher.codeHash(purpose, email, code),
            tries: 0,
          })
          .expire(key, CODE_TTL_SECONDS)
          .exec(),
      ),
    );
    return code;
  }

  /** True only for the newest, unused, unexpired code. A true answer uses it. */
  async consumeCode(
    purpose: CodePurpose,
    email: string,
    code: string,
  ): Promise<boolean> {
    const key = this.codeKey(purpose, email);
    const stored = await this.run(() => this.redis.hget(key, 'codeHash'));
    if (!stored) return false;

    if (!hexHashesMatch(stored, this.hasher.codeHash(purpose, email, code))) {
      await this.run(() =>
        this.redis.eval(RECORD_WRONG_TRY, 1, key, MAX_CODE_TRIES),
      );
      return false;
    }
    // Only one of two parallel correct tries deletes the key.
    return (await this.run(() => this.redis.del(key))) === 1;
  }

  async savePendingSignUp(email: string, passwordHash: string): Promise<void> {
    const value: PendingSignUp = { passwordHash };
    await this.run(() =>
      this.redis.set(
        this.pendingKey(email),
        JSON.stringify(value),
        'EX',
        PENDING_SIGNUP_TTL_SECONDS,
      ),
    );
  }

  /** Reads and deletes the pending sign-up in one step. */
  async takePendingSignUp(email: string): Promise<PendingSignUp | null> {
    const raw = await this.run(() => this.redis.getdel(this.pendingKey(email)));
    if (!raw) return null;
    try {
      const parsed = pendingSignUpSchema.safeParse(JSON.parse(raw));
      return parsed.success ? parsed.data : null;
    } catch {
      return null;
    }
  }

  async deleteEverythingFor(email: string): Promise<void> {
    await this.run(() =>
      this.redis.del(
        this.pendingKey(email),
        ...PURPOSES.map((purpose) => this.codeKey(purpose, email)),
      ),
    );
  }

  private codeKey(purpose: CodePurpose, email: string): string {
    return `otp:${purpose}:${this.hasher.emailKey(email)}`;
  }

  private pendingKey(email: string): string {
    return `signup:${this.hasher.emailKey(email)}`;
  }

  private async run<T>(command: () => Promise<T>): Promise<T> {
    try {
      return await command();
    } catch {
      this.logger.warn('Redis command failed');
      throw authErrors.authUnavailable();
    }
  }
}

// `multi().exec()` resolves with per-command errors instead of rejecting.
function assertTransactionSucceeded(
  results: [error: Error | null, result: unknown][] | null,
): void {
  if (!results) throw new Error('Redis transaction was aborted');
  for (const [error] of results) {
    if (error) throw error;
  }
}
