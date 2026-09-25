import { Injectable, Logger } from '@nestjs/common';
import type { CodePurpose } from './auth.schemas';

export type CodeEmail = { to: string; purpose: CodePurpose; code: string };

/** Provider-neutral. The provider (Resend, Amazon SES, …) is not chosen yet. */
export abstract class EmailSender {
  abstract sendCode(email: CodeEmail): Promise<void>;
}

/**
 * EMAIL_TRANSPORT=console, local development only. It is the one place that
 * may log a code; production rejects this transport at startup.
 */
@Injectable()
export class ConsoleEmailSender extends EmailSender {
  private readonly logger = new Logger('ConsoleEmailSender');

  sendCode({ to, purpose, code }: CodeEmail): Promise<void> {
    this.logger.log(`[dev email] ${purpose} code for ${to}: ${code}`);
    return Promise.resolve();
  }
}
