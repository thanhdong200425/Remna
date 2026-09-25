import { Injectable, Logger } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { OAuth2Client } from 'google-auth-library';
import { authErrors } from './auth-api.exception';

export type GoogleIdentity = { sub: string; email: string };

@Injectable()
export class GoogleIdTokenVerifier {
  private readonly logger = new Logger(GoogleIdTokenVerifier.name);
  private readonly client = new OAuth2Client();
  private readonly audience?: string;

  constructor(config: ConfigService) {
    this.audience = config.get<string>('GOOGLE_OAUTH_WEB_CLIENT_ID');
  }

  /**
   * Checks the signature, `iss`, `aud` (the web client ID the Android app
   * passes as `serverClientId`) and `exp`, and requires a verified email.
   */
  async verify(idToken: string): Promise<GoogleIdentity> {
    if (!this.audience) {
      this.logger.warn('GOOGLE_OAUTH_WEB_CLIENT_ID is not set');
      throw authErrors.authUnavailable();
    }

    let payload;
    try {
      const ticket = await this.client.verifyIdToken({
        idToken,
        audience: this.audience,
      });
      payload = ticket.getPayload();
    } catch {
      throw authErrors.googleTokenInvalid();
    }

    if (!payload?.sub || !payload.email || payload.email_verified !== true) {
      throw authErrors.googleTokenInvalid();
    }
    return { sub: payload.sub, email: payload.email };
  }
}
