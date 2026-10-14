import { ConfigService } from '@nestjs/config';
import { CODE_TTL_SECONDS } from './auth-code.service';
import type { CodePurpose } from './auth.schemas';
import { type CodeEmail, EmailSender } from './email-sender';

const RESEND_URL = 'https://api.resend.com/emails';
const SEND_TIMEOUT_MS = 10_000;

/** What the email is for, in the subject line. */
const PURPOSE_TEXT: Record<CodePurpose, string> = {
  signup: 'create your account',
  login: 'sign in',
  password_reset: 'set a new password',
};

/**
 * EMAIL_TRANSPORT=resend. One HTTP call per email, so no SDK.
 *
 * A failed send throws. `AuthService` then answers `503 AUTH_UNAVAILABLE`,
 * and the user can ask for a new code.
 */
/** Built by the factory in `AuthModule`, so a test can give its own `fetch`. */
export class ResendEmailSender extends EmailSender {
  private readonly apiKey: string;
  private readonly from: string;

  constructor(
    config: ConfigService,
    private readonly send: typeof fetch = fetch,
  ) {
    super();
    this.apiKey = config.getOrThrow<string>('RESEND_API_KEY');
    this.from = config.getOrThrow<string>('EMAIL_FROM');
  }

  async sendCode({ to, purpose, code }: CodeEmail): Promise<void> {
    const minutes = Math.round(CODE_TTL_SECONDS / 60);
    const text = [
      `Your Remnas code is ${code}.`,
      `Use it to ${PURPOSE_TEXT[purpose]}. It works for ${minutes} minutes.`,
      'If you did not ask for this code, you can ignore this email.',
    ].join('\n\n');

    const response = await this.send(RESEND_URL, {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${this.apiKey}`,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        from: this.from,
        to: [to],
        subject: `Your Remnas code: ${code}`,
        text,
      }),
      signal: AbortSignal.timeout(SEND_TIMEOUT_MS),
    });
    if (!response.ok) {
      // Not the body: it can repeat the address of the user.
      throw new Error(`Resend answered ${response.status}`);
    }
  }
}
