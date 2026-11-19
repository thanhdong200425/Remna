import { randomUUID } from 'node:crypto';
import { HttpStatus, Injectable, Logger } from '@nestjs/common';
import { AnalysisRepository } from '../analysis/analysis.repository';
import { ImageStorageService } from '../analysis/image-storage.service';
import type { AppLanguage } from '../common/language';
import { AuthApiException, authErrors } from './auth-api.exception';
import { AuthCodeService } from './auth-code.service';
import { AuthHasher } from './auth-hasher';
import {
  AuthRateLimiter,
  RESEND_AFTER_SECONDS,
} from './auth-rate-limiter.service';
import {
  ACCESS_TOKEN_TTL_SECONDS,
  AuthTokensService,
  REFRESH_TOKEN_TTL_SECONDS,
} from './auth-tokens.service';
import {
  AuthRepository,
  UniqueConstraintError,
  type UserRecord,
} from './auth.repository';
import {
  type AuthUserResponse,
  type CodePurpose,
  type SessionResponse,
  updateProfileSchema,
} from './auth.schemas';
import { EmailSender } from './email-sender';
import { GoogleIdTokenVerifier } from './google-id-token.verifier';
import { PasswordService } from './password.service';

type Client = { deviceId: string; ip: string };

export type EmailCheckResult = { next: 'password' | 'google' | 'signup' };
export type CodeSentResult = { resendAfterSeconds: number };

/** The flows of docs/auth-contract.md. Emails are already trimmed and lowercase. */
@Injectable()
export class AuthService {
  private readonly logger = new Logger(AuthService.name);

  constructor(
    private readonly repository: AuthRepository,
    private readonly tokens: AuthTokensService,
    private readonly passwords: PasswordService,
    private readonly codes: AuthCodeService,
    private readonly hasher: AuthHasher,
    private readonly limits: AuthRateLimiter,
    private readonly emails: EmailSender,
    private readonly google: GoogleIdTokenVerifier,
    private readonly productData: AnalysisRepository,
    private readonly screenshots: ImageStorageService,
  ) {}

  async checkEmail(
    input: { email: string } & Client,
  ): Promise<EmailCheckResult> {
    // IP first: a request over the IP limit must not create a new device key.
    await this.limits.consume([
      ['check-ip', input.ip],
      ['check-device', input.deviceId],
    ]);
    const user = await this.repository.findUserByEmail(input.email);
    if (!user) return { next: 'signup' };
    return { next: user.passwordHash ? 'password' : 'google' };
  }

  /**
   * The per-email send limits count only once an email will really go out,
   * so a user who fixes a weak password is not told to wait 60 seconds.
   */
  async signUp(
    input: {
      email: string;
      password: string;
      language?: AppLanguage;
    } & Client,
  ): Promise<CodeSentResult> {
    const { email } = input;
    await this.limits.assertDailyEmailAvailable();
    await this.limits.consume([['send-ip', input.ip]]);

    const password = await this.passwords.validate(
      input.password,
      email,
      'password',
    );
    if (await this.repository.findUserByEmail(email)) {
      throw authErrors.emailTaken();
    }

    await this.consumeEmailSendLimits(email);
    await this.codes.savePendingSignUp(
      email,
      await this.passwords.hash(password),
    );
    await this.sendCode('signup', email, input.language);
    return { resendAfterSeconds: RESEND_AFTER_SECONDS };
  }

  async verifySignUp(
    input: { email: string; code: string } & Client,
  ): Promise<SessionResponse> {
    const { email } = input;
    await this.limits.consume([['code-ip', input.ip]]);

    if (!(await this.codes.consumeCode('signup', email, input.code))) {
      throw authErrors.invalidCode();
    }
    const pending = await this.codes.takePendingSignUp(email);
    if (!pending) throw authErrors.invalidCode();

    // For example, created with Google while the code was on its way.
    if (await this.repository.findUserByEmail(email)) {
      throw authErrors.emailTaken();
    }
    let user: UserRecord;
    try {
      user = await this.repository.createPasswordUser(
        email,
        pending.passwordHash,
      );
    } catch (error) {
      if (error instanceof UniqueConstraintError) throw authErrors.emailTaken();
      throw error;
    }
    return this.startSession(user, input.deviceId);
  }

  /** Unknown email, Google-only account and wrong password answer the same way. */
  async logIn(
    input: { email: string; password: string } & Client,
  ): Promise<SessionResponse> {
    const emailKey = this.hasher.emailKey(input.email);
    await this.limits.consume([['login-ip', input.ip]]);
    await this.limits.assertLoginAllowed(emailKey);

    const user = await this.repository.findUserByEmail(input.email);
    const valid = user?.passwordHash
      ? await this.passwords.verify(user.passwordHash, input.password)
      : await this.passwords.verifyDummy(input.password);

    if (!user || !valid) {
      await this.limits.recordLoginFailure(emailKey);
      throw authErrors.invalidCredentials();
    }
    await this.limits.resetLoginFailures(emailKey);
    return this.startSession(user, input.deviceId);
  }

  /** Answers the same way whether or not the email has an account. */
  async requestCode(
    input: {
      email: string;
      purpose: Extract<CodePurpose, 'login' | 'password_reset'>;
      language?: AppLanguage;
    } & Client,
  ): Promise<CodeSentResult> {
    const { email } = input;
    await this.limits.assertDailyEmailAvailable();
    await this.limits.consume([['send-ip', input.ip]]);
    await this.consumeEmailSendLimits(email);

    if (await this.repository.findUserByEmail(email)) {
      await this.sendCode(input.purpose, email, input.language);
    }
    return { resendAfterSeconds: RESEND_AFTER_SECONDS };
  }

  async logInWithCode(
    input: { email: string; code: string } & Client,
  ): Promise<SessionResponse> {
    await this.limits.consume([['code-ip', input.ip]]);
    if (!(await this.codes.consumeCode('login', input.email, input.code))) {
      throw authErrors.invalidCode();
    }
    const user = await this.repository.findUserByEmail(input.email);
    if (!user) throw authErrors.invalidCode();
    return this.startSession(user, input.deviceId);
  }

  async resetPassword(
    input: { email: string; code: string; newPassword: string } & Client,
  ): Promise<SessionResponse> {
    const { email } = input;
    await this.limits.consume([['code-ip', input.ip]]);

    // Before the code check, so a weak password does not use up a code try.
    const password = await this.passwords.validate(
      input.newPassword,
      email,
      'newPassword',
    );
    if (!(await this.codes.consumeCode('password_reset', email, input.code))) {
      throw authErrors.invalidCode();
    }
    const found = await this.repository.findUserByEmail(email);
    if (!found) throw authErrors.invalidCode();

    const user = await this.repository.setPasswordAndRevokeSessions(
      found.id,
      await this.passwords.hash(password),
    );
    await this.limits.resetLoginFailures(this.hasher.emailKey(email));
    return this.startSession(user, input.deviceId);
  }

  async signInWithGoogle(
    input: { idToken: string } & Client,
  ): Promise<SessionResponse & { isNewUser: boolean }> {
    await this.limits.consume([['google-ip', input.ip]]);
    const identity = await this.google.verify(input.idToken);
    const email = identity.email.trim().toLowerCase();

    let user = await this.repository.findUserByGoogleSub(identity.sub);
    let isNewUser = false;
    if (!user) {
      const sameEmail = await this.repository.findUserByEmail(email);
      if (sameEmail?.googleSub) throw authErrors.emailTaken();
      try {
        if (sameEmail) {
          // Safe: every account has a verified email.
          user = await this.repository.linkGoogle(sameEmail.id, identity.sub);
        } else {
          user = await this.repository.createGoogleUser(email, identity.sub);
          isNewUser = true;
        }
      } catch (error) {
        if (!(error instanceof UniqueConstraintError)) throw error;
        // A parallel request (a double tap) created or linked it first.
        user = await this.repository.findUserByGoogleSub(identity.sub);
        if (!user) throw authErrors.emailTaken();
        isNewUser = false;
      }
    }
    return { ...(await this.startSession(user, input.deviceId)), isNewUser };
  }

  /** Rotation with reuse detection: an old token revokes the whole login. */
  async refresh(
    input: { refreshToken: string } & Client,
  ): Promise<SessionResponse> {
    await this.limits.consume([['refresh-ip', input.ip]]);
    const session = await this.repository.findSessionByHash(
      this.tokens.hashRefreshToken(input.refreshToken),
    );
    if (!session) throw authErrors.invalidRefreshToken();
    if (session.revokedAt) {
      await this.repository.revokeFamily(session.familyId);
      throw authErrors.invalidRefreshToken();
    }
    if (session.expiresAt.getTime() <= Date.now()) {
      throw authErrors.invalidRefreshToken();
    }

    const next = this.tokens.newRefreshToken();
    const user = await this.repository.rotateSession(session, {
      refreshTokenHash: next.hash,
      expiresAt: refreshExpiry(),
    });
    if (!user) {
      // Another request used this token first: treat it as reuse.
      await this.repository.revokeFamily(session.familyId);
      throw authErrors.invalidRefreshToken();
    }
    return this.sessionBody(user, session.familyId, next.token);
  }

  /**
   * Idempotent, and it still works while Redis is down: it only removes
   * access, so it skips the rate limit instead of failing.
   */
  async logOut(input: { refreshToken: string } & Client): Promise<void> {
    try {
      await this.limits.consume([['refresh-ip', input.ip]]);
    } catch (error) {
      const redisDown =
        error instanceof AuthApiException && error.code === 'AUTH_UNAVAILABLE';
      if (!redisDown) throw error;
    }
    const session = await this.repository.findSessionByHash(
      this.tokens.hashRefreshToken(input.refreshToken),
    );
    if (session) await this.repository.revokeFamily(session.familyId);
  }

  async getAccount(userId: string): Promise<AuthUserResponse> {
    const user = await this.repository.findUserById(userId);
    if (!user) throw authErrors.unauthenticated();
    return toAuthUser(user);
  }

  /** Idempotent: the same body gives the same account. */
  async updateProfile(
    userId: string,
    input: unknown,
  ): Promise<AuthUserResponse> {
    const body = updateProfileSchema.safeParse(input ?? {});
    if (!body.success) {
      throw new AuthApiException(
        HttpStatus.BAD_REQUEST,
        'INVALID_DISPLAY_NAME',
        'The name is not valid.',
        { fieldErrors: { displayName: body.error.issues[0].message } },
      );
    }
    const user = await this.repository.updateDisplayName(
      userId,
      body.data.displayName,
    );
    if (!user) throw authErrors.unauthenticated();
    return toAuthUser(user);
  }

  /**
   * Deletes the user and everything the user owns.
   *
   * PostgreSQL deletes the sessions, screenshots, analyses, items, scan counts
   * and feedback with the user (ON DELETE CASCADE). The screenshot files are not in PostgreSQL, so
   * their keys are read before the rows are gone and the files are deleted
   * after. Rows first, files second: a file without a row cannot be read by
   * anyone, but a row without a file would be a broken item.
   */
  async deleteAccount(userId: string): Promise<void> {
    const user = await this.repository.findUserById(userId);
    if (!user) throw authErrors.unauthenticated();
    const storageKeys = await this.productData.screenshotKeysOf(user.id);
    await this.repository.deleteUser(user.id);
    await this.deleteScreenshotFiles(storageKeys);
    try {
      await this.codes.deleteEverythingFor(user.email);
    } catch {
      // The keys expire on their own within 30 minutes.
      this.logger.warn('Could not delete Redis keys of a deleted account');
    }
  }

  /** One file that cannot be deleted must not keep the others on disk. */
  private async deleteScreenshotFiles(storageKeys: string[]): Promise<void> {
    const results = await Promise.allSettled(
      storageKeys.map((key) => this.screenshots.delete(key)),
    );
    const failed = results.filter((result) => result.status === 'rejected');
    if (failed.length > 0) {
      this.logger.warn(
        `Could not delete ${failed.length} screenshot files of a deleted account`,
      );
    }
  }

  private async consumeEmailSendLimits(email: string): Promise<void> {
    const emailKey = this.hasher.emailKey(email);
    await this.limits.consume([
      ['send-cooldown', emailKey],
      ['send-email', emailKey],
    ]);
  }

  /** The language comes with each request. No column stores it. */
  private async sendCode(
    purpose: CodePurpose,
    email: string,
    language: AppLanguage = 'en',
  ): Promise<void> {
    await this.limits.consumeDailyEmail();
    const code = await this.codes.issueCode(purpose, email);
    try {
      await this.emails.sendCode({ to: email, purpose, code, language });
    } catch {
      this.logger.warn(`Sending a ${purpose} code failed`);
      throw authErrors.authUnavailable();
    }
  }

  private async startSession(
    user: UserRecord,
    deviceId: string,
  ): Promise<SessionResponse> {
    const familyId = randomUUID();
    const refresh = this.tokens.newRefreshToken();
    await this.repository.createSession({
      userId: user.id,
      familyId,
      deviceId,
      refreshTokenHash: refresh.hash,
      expiresAt: refreshExpiry(),
    });
    return this.sessionBody(user, familyId, refresh.token);
  }

  private sessionBody(
    user: UserRecord,
    familyId: string,
    refreshToken: string,
  ): SessionResponse {
    return {
      accessToken: this.tokens.signAccessToken(user.id, familyId),
      accessTokenExpiresIn: ACCESS_TOKEN_TTL_SECONDS,
      refreshToken,
      refreshTokenExpiresIn: REFRESH_TOKEN_TTL_SECONDS,
      user: toAuthUser(user),
    };
  }
}

function toAuthUser(user: UserRecord): AuthUserResponse {
  return {
    id: user.id,
    email: user.email,
    hasPassword: user.passwordHash !== null,
    hasGoogle: user.googleSub !== null,
    displayName: user.displayName,
  };
}

function refreshExpiry(): Date {
  return new Date(Date.now() + REFRESH_TOKEN_TTL_SECONDS * 1_000);
}
