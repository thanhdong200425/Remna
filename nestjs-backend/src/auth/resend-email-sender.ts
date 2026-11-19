import { ConfigService } from '@nestjs/config';
import { CODE_TTL_SECONDS } from './auth-code.service';
import { codeEmailContent } from './code-email';
import { type CodeEmail, EmailSender } from './email-sender';

const RESEND_URL = 'https://api.resend.com/emails';
const SEND_TIMEOUT_MS = 10_000;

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

  async sendCode({ to, purpose, code, language }: CodeEmail): Promise<void> {
    const minutes = Math.round(CODE_TTL_SECONDS / 60);
    const { subject, text, html } = codeEmailContent(
      purpose,
      code,
      minutes,
      language,
    );

    const response = await this.send(RESEND_URL, {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${this.apiKey}`,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        from: this.from,
        to: [to],
        subject,
        text,
        html,
      }),
      signal: AbortSignal.timeout(SEND_TIMEOUT_MS),
    });
    if (!response.ok) {
      // Not the body: it can repeat the address of the user.
      throw new Error(`Resend answered ${response.status}`);
    }
  }
}
