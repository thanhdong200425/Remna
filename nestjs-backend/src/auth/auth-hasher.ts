import { createHmac, timingSafeEqual } from 'node:crypto';
import { Injectable } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import type { CodePurpose } from './auth.schemas';

/** HMACs keyed by AUTH_HMAC_SECRET, so Redis never holds a plain email or code. */
@Injectable()
export class AuthHasher {
  private readonly secret: string;

  constructor(config: ConfigService) {
    this.secret = config.getOrThrow<string>('AUTH_HMAC_SECRET');
  }

  /** The email as it appears in Redis keys and rate-limit keys. */
  emailKey(email: string): string {
    return this.hmac(email);
  }

  codeHash(purpose: CodePurpose, email: string, code: string): string {
    return this.hmac(`${purpose}:${email}:${code}`);
  }

  private hmac(value: string): string {
    return createHmac('sha256', this.secret).update(value).digest('hex');
  }
}

export function hexHashesMatch(left: string, right: string): boolean {
  const a = Buffer.from(left, 'hex');
  const b = Buffer.from(right, 'hex');
  return a.length === b.length && timingSafeEqual(a, b);
}
