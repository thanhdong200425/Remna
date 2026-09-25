import { createHash, randomBytes } from 'node:crypto';
import { Injectable } from '@nestjs/common';
import { JwtService } from '@nestjs/jwt';
import { z } from 'zod';

export const ACCESS_TOKEN_TTL_SECONDS = 15 * 60;
export const REFRESH_TOKEN_TTL_SECONDS = 60 * 24 * 60 * 60;
export const ACCESS_TOKEN_ISSUER = 'remna-api';
export const ACCESS_TOKEN_AUDIENCE = 'remna-android';

const claimsSchema = z.object({ sub: z.uuid(), sid: z.uuid() });

export type AccessTokenClaims = { userId: string; familyId: string };

@Injectable()
export class AuthTokensService {
  constructor(private readonly jwt: JwtService) {}

  /** HS256 with JWT_ACCESS_SECRET; issuer, audience and TTL come from the module. */
  signAccessToken(userId: string, familyId: string): string {
    return this.jwt.sign({ sid: familyId }, { subject: userId });
  }

  /** Checks signature, `iss`, `aud` and `exp` only. It never reads the database. */
  verifyAccessToken(token: string): AccessTokenClaims | null {
    try {
      const claims = claimsSchema.safeParse(this.jwt.verify(token));
      return claims.success
        ? { userId: claims.data.sub, familyId: claims.data.sid }
        : null;
    } catch {
      return null;
    }
  }

  newRefreshToken(): { token: string; hash: string } {
    const token = randomBytes(32).toString('base64url');
    return { token, hash: this.hashRefreshToken(token) };
  }

  /** A fast hash is enough: the token is 32 random bytes. */
  hashRefreshToken(token: string): string {
    return createHash('sha256').update(token).digest('hex');
  }
}
