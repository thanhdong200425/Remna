import { createHash } from 'node:crypto';
import { Injectable, Logger } from '@nestjs/common';

const RANGE_URL = 'https://api.pwnedpasswords.com/range/';
const TIMEOUT_MS = 2_000;

/**
 * Have I Been Pwned "Pwned Passwords" with k-anonymity: only the first 5 hex
 * characters of the SHA-1 hash leave the server. Fails open, so an outside
 * service cannot block sign-ups.
 */
@Injectable()
export class BreachedPasswordChecker {
  private readonly logger = new Logger(BreachedPasswordChecker.name);

  async isBreached(password: string): Promise<boolean> {
    const hash = createHash('sha1')
      .update(password, 'utf8')
      .digest('hex')
      .toUpperCase();
    const prefix = hash.slice(0, 5);
    const suffix = hash.slice(5);

    try {
      const response = await fetch(`${RANGE_URL}${prefix}`, {
        headers: { 'Add-Padding': 'true', 'User-Agent': 'remna-api' },
        signal: AbortSignal.timeout(TIMEOUT_MS),
      });
      if (!response.ok) {
        this.logger.warn(`Breached password check answered ${response.status}`);
        return false;
      }
      // Lines are `SUFFIX:COUNT`. Padding lines have a count of 0.
      return (await response.text()).split('\n').some((line) => {
        const [lineSuffix, count] = line.trim().split(':');
        return lineSuffix === suffix && Number(count) > 0;
      });
    } catch {
      this.logger.warn('Breached password check failed; allowing the password');
      return false;
    }
  }
}
