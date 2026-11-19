import { Injectable, Logger } from '@nestjs/common';
import type { AppLanguage } from '../common/language';
import type { CodePurpose } from './auth.schemas';

export type CodeEmail = {
  to: string;
  purpose: CodePurpose;
  code: string;
  /** The language of the email text. */
  language: AppLanguage;
};

/** Provider-neutral. `EMAIL_TRANSPORT` picks the class in `AuthModule`. */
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

  sendCode({ to, purpose, code, language }: CodeEmail): Promise<void> {
    this.logger.log(
      `[dev email] ${purpose} code (${language}) for ${to}: ${code}`,
    );
    return Promise.resolve();
  }
}
