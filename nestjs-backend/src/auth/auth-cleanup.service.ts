import {
  Injectable,
  Logger,
  type OnApplicationBootstrap,
  type OnApplicationShutdown,
} from '@nestjs/common';
import { AuthRepository } from './auth.repository';

const CLEANUP_INTERVAL_MS = 60 * 60 * 1_000;

/**
 * Deletes session rows after their `expiresAt`. A rotated row lives until
 * then, so a reused old token can still revoke its family.
 */
@Injectable()
export class AuthCleanupService
  implements OnApplicationBootstrap, OnApplicationShutdown
{
  private readonly logger = new Logger(AuthCleanupService.name);
  private timer?: NodeJS.Timeout;

  constructor(private readonly repository: AuthRepository) {}

  onApplicationBootstrap(): void {
    void this.cleanup();
    this.timer = setInterval(() => void this.cleanup(), CLEANUP_INTERVAL_MS);
    this.timer.unref();
  }

  onApplicationShutdown(): void {
    if (this.timer) clearInterval(this.timer);
  }

  private async cleanup(): Promise<void> {
    try {
      const count = await this.repository.deleteExpiredSessions(new Date());
      if (count > 0) this.logger.log(`Deleted ${count} expired sessions`);
    } catch {
      this.logger.warn('Session cleanup failed');
    }
  }
}
